package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Los cambios que se hacen en la interfaz a una gui que arma un plugin. No se guarda la gui entera, solo lo distinto,
 * así el plugin sigue mandando sus datos (textos, páginas, puestos...) y encima se le aplica lo cambiado.
 */
public final class Overrides {
    /** Con esto en un objeto, el cambio vale para todos los que se llamen parecido: "fila_*". */
    public static final String LIKE = "_like";
    /** En un texto cambiado, lo que mandaba el plugin. */
    private static final String ORIGINAL = "{original}";
    private static final Set<String> OWN = Set.of("gui_id", "elements", "vars");

    private Overrides() {}

    private static Map<String, JsonObject> byId(JsonObject gui) {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (JsonObject e : J.objects(J.arr(gui, "elements"))) {
            String id = J.str(e, "id", J.str(e, "type", "?")), key = id;
            for (int n = 2; out.containsKey(key); n++) key = id + "#" + n;
            out.put(key, e);
        }
        return out;
    }

    static boolean like(String pattern, String id) {
        return pattern.endsWith("*") ? id.startsWith(pattern.substring(0, pattern.length() - 1)) : pattern.equals(id);
    }

    private static boolean plain(JsonElement e) {
        if (e == null || !e.isJsonPrimitive()) return false;
        try {
            Double.parseDouble(e.getAsString().trim());
            return true;
        } catch (NumberFormatException x) {
            return false;
        }
    }

    private static JsonElement number(double d) {
        d = Math.round(d * 1000) / 1000d;
        return d == Math.rint(d) ? new JsonPrimitive((long) d) : new JsonPrimitive(d);
    }

    private static JsonObject keys(JsonObject base, JsonObject edited, Set<String> skip, boolean moves) {
        JsonObject out = new JsonObject();
        Set<String> all = new LinkedHashSet<>(base.keySet());
        all.addAll(edited.keySet());
        boolean sameAnchor = J.str(base, "anchor", "center").equals(J.str(edited, "anchor", "center"));
        for (String k : all) {
            if (skip.contains(k)) continue;
            JsonElement a = base.get(k), b = edited.get(k);
            if (same(a, b)) continue;
            // Mover se guarda como "tanto más a la derecha": si el plugin cambia el sitio, el ajuste se conserva
            if (moves && sameAnchor && (k.equals("x") || k.equals("y")) && (a == null || plain(a)) && plain(b)) {
                out.add("+" + k, number(b.getAsDouble() - (a == null ? 0 : a.getAsDouble())));
                continue;
            }
            out.add(k, b == null ? JsonNull.INSTANCE : b.deepCopy());
        }
        return out;
    }

    private static boolean same(JsonElement a, JsonElement b) {
        if (a == null || b == null) return a == b;
        if (plain(a) && plain(b)) return Math.abs(a.getAsDouble() - b.getAsDouble()) < 1e-6;
        return a.equals(b);
    }

    /**
     * base: lo que mandó el plugin; edited: cómo quedó en la interfaz; old: los cambios que ya había.
     * Lo que old dice de objetos que ahora no están (otra página, otro jugador) se conserva.
     */
    public static JsonObject diff(JsonObject base, JsonObject edited, JsonObject old) {
        JsonObject out = new JsonObject();
        JsonObject view = keys(base, edited, OWN, false);
        if (!view.isEmpty()) out.add("view", view);
        // Las variables van una por una: las que no se tocaron las sigue poniendo el plugin
        JsonObject vars = keys(J.obj(base, "vars"), J.obj(edited, "vars"), Set.of(), false);
        if (!vars.isEmpty()) out.add("vars", vars);

        Map<String, JsonObject> before = byId(base), after = byId(edited);
        JsonObject elements = new JsonObject();
        JsonArray added = new JsonArray(), hidden = new JsonArray();
        for (Map.Entry<String, JsonObject> e : after.entrySet()) {
            JsonObject b = before.get(e.getKey());
            if (b == null) {
                added.add(e.getValue().deepCopy());
                continue;
            }
            JsonObject d = keys(b, e.getValue(), Set.of("id"), true);
            if (!d.isEmpty()) elements.add(J.str(d, LIKE, e.getKey()), d);
        }
        for (String id : before.keySet()) if (!after.containsKey(id)) hidden.add(id);

        if (old != null) {
            for (Map.Entry<String, JsonElement> e : J.obj(old, "elements").entrySet()) {
                boolean here = before.keySet().stream().anyMatch(id -> like(e.getKey(), id));
                if (!here && !elements.has(e.getKey())) elements.add(e.getKey(), e.getValue());
            }
            for (String id : J.list(old, "hidden")) if (!before.containsKey(id)) hidden.add(id);
        }
        if (!elements.isEmpty()) out.add("elements", elements);
        if (!added.isEmpty()) out.add("added", added);
        if (!hidden.isEmpty()) out.add("hidden", hidden);

        List<String> usual = new ArrayList<>();
        for (String id : before.keySet()) if (after.containsKey(id)) usual.add(id);
        for (String id : after.keySet()) if (!before.containsKey(id)) usual.add(id);
        List<String> now = new ArrayList<>(after.keySet());
        if (!now.equals(usual)) {
            JsonArray order = new JsonArray();
            now.forEach(order::add);
            out.add("order", order);
        }
        return out;
    }

    public static boolean empty(JsonObject overrides) {
        return overrides == null || overrides.isEmpty();
    }

    private static void merge(JsonObject to, JsonObject changes) {
        for (Map.Entry<String, JsonElement> e : changes.entrySet()) {
            String k = e.getKey();
            JsonElement v = e.getValue();
            if (k.startsWith("+")) {
                k = k.substring(1);
                JsonElement now = to.get(k);
                if (now == null || plain(now)) to.add(k, number((now == null ? 0 : now.getAsDouble()) + v.getAsDouble()));
            } else if (v.isJsonNull()) to.remove(k);
            else if (k.equals("text") && v.isJsonPrimitive() && v.getAsString().contains(ORIGINAL)) to.addProperty(k, v.getAsString().replace(ORIGINAL, J.str(to, "text", "")));
            else to.add(k, v.deepCopy());
        }
    }

    /** Devuelve una gui nueva; la de entrada no se toca. */
    public static JsonObject apply(JsonObject base, JsonObject overrides) { return apply(base, overrides, false); }

    /**
     * Para la interfaz: lo que vale para varios parecidos va solo en el primero, marcado con {@link #LIKE}.
     * Así al guardar vuelve a salir un solo cambio y no uno por cada uno.
     */
    static JsonObject editable(JsonObject base, JsonObject overrides) { return apply(base, overrides, true); }

    private static JsonObject apply(JsonObject base, JsonObject overrides, boolean editable) {
        JsonObject out = base.deepCopy();
        if (empty(overrides)) return out;
        merge(out, J.obj(overrides, "view"));
        if (J.has(overrides, "vars")) {
            JsonObject vars = J.obj(out, "vars");
            merge(vars, J.obj(overrides, "vars"));
            out.add("vars", vars);
        }
        JsonObject elements = J.obj(overrides, "elements");
        Set<String> hidden = new HashSet<>(J.list(overrides, "hidden"));
        List<Map.Entry<String, JsonElement>> patterns = elements.entrySet().stream().filter(e -> e.getKey().endsWith("*")).toList();
        Set<String> shown = new HashSet<>();
        Map<String, JsonObject> all = new LinkedHashMap<>();
        for (Map.Entry<String, JsonObject> e : byId(out).entrySet()) {
            String id = e.getKey();
            if (hidden.contains(id)) continue;
            for (Map.Entry<String, JsonElement> p : patterns) {
                if (!like(p.getKey(), id) || !p.getValue().isJsonObject()) continue;
                if (editable && (elements.has(id) || !shown.add(p.getKey()))) continue;
                merge(e.getValue(), p.getValue().getAsJsonObject());
                if (!editable) e.getValue().remove(LIKE);
            }
            if (elements.has(id) && elements.get(id).isJsonObject()) merge(e.getValue(), elements.getAsJsonObject(id));
            all.put(id, e.getValue());
        }
        for (JsonObject a : J.objects(J.arr(overrides, "added"))) all.putIfAbsent(J.str(a, "id", "?"), a.deepCopy());

        List<JsonObject> list = new ArrayList<>(all.values());
        List<String> order = J.list(overrides, "order");
        if (!order.isEmpty()) {
            // Los que se reordenaron ocupan, en su orden nuevo, los puestos que tenían entre todos
            Map<String, Integer> at = new HashMap<>();
            for (int i = 0; i < order.size(); i++) at.putIfAbsent(order.get(i), i);
            List<Integer> places = new ArrayList<>();
            List<String> ids = new ArrayList<>(all.keySet()), moved = new ArrayList<>();
            for (int i = 0; i < ids.size(); i++) if (at.containsKey(ids.get(i))) { places.add(i); moved.add(ids.get(i)); }
            moved.sort((a, b) -> Integer.compare(at.get(a), at.get(b)));
            for (int i = 0; i < places.size(); i++) list.set(places.get(i), all.get(moved.get(i)));
        }
        JsonArray a = new JsonArray();
        list.forEach(a::add);
        out.add("elements", a);
        return out;
    }
}
