package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.event.GuiVariableChangeEvent;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Las variables que las guis escriben como {nombre}. A cada jugador solo se le mandan las que alguna gui usa,
 * y de esas solo las que cambiaron.
 */
public final class Variables {
    private static final String FILE = "variables.json";
    private static final int POLL_TICKS = 10;
    public static final Pattern NAME = Pattern.compile("[a-zA-Z0-9_.\\-]{1,48}");

    /** De un plugin: se calcula sola cada cierto tiempo. player es null en las de todo el server. */
    private record Provider(String name, String about, String owner, int period, boolean global, Function<Player, String> value) {}

    /** Creada en la interfaz: guarda su valor por jugador o para todo el server. */
    public record Def(String name, String about, String initial, boolean global) {}

    private final Plugin plugin;
    private final GuiCore core;
    private final Map<String, Provider> providers = new ConcurrentHashMap<>();
    private final Map<String, Def> defs = new LinkedHashMap<>();
    private final Map<String, String> saved = new HashMap<>();
    /** Las que puso un plugin a mano para todos. */
    private final Map<String, String> pushedAll = new ConcurrentHashMap<>();
    private Set<String> used = Set.of();
    /** Las que aparecieron en algo que mandó un plugin sobre la marcha, como un texto. */
    private final Set<String> noticed = ConcurrentHashMap.newKeySet();
    private volatile boolean dirty = true, usedDirty = true;
    private long tick;

    Variables(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
        provide("ViciontGuis", "muertes", "Veces que ha muerto", 40, p -> String.valueOf(p.getStatistic(Statistic.DEATHS)));
        provide("ViciontGuis", "mobs_matados", "Mobs que ha matado", 40, p -> String.valueOf(p.getStatistic(Statistic.MOB_KILLS)));
        provide("ViciontGuis", "jugadores_matados", "Jugadores que ha matado", 40, p -> String.valueOf(p.getStatistic(Statistic.PLAYER_KILLS)));
        provide("ViciontGuis", "tiempo_jugado", "Segundos que lleva jugados", 20, p -> String.valueOf(p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20));
        provideAll("ViciontGuis", "tps", "TPS del server", 40, () -> String.format(Locale.ROOT, "%.1f", Math.min(20d, Bukkit.getTPS()[0])));
        provideAll("ViciontGuis", "cupo", "Máximo de jugadores", 200, () -> String.valueOf(Bukkit.getMaxPlayers()));
        load();
    }

    void load() {
        defs.clear();
        saved.clear();
        JsonObject o = core.store.read(FILE);
        for (JsonObject d : J.objects(J.arr(o, "defs"))) add(d);
        for (var e : J.obj(o, "values").entrySet()) if (e.getValue().isJsonPrimitive()) saved.put(e.getKey(), e.getValue().getAsString());
        dirty = usedDirty = true;
    }

    private void add(JsonObject d) {
        String name = J.str(d, "name", "");
        if (NAME.matcher(name).matches()) defs.put(name, new Def(name, J.str(d, "about", ""), J.str(d, "default", ""), J.str(d, "scope", "player").equals("global")));
    }

    void define(JsonArray list) {
        defs.clear();
        for (JsonObject d : J.objects(list)) add(d);
        saved.keySet().retainAll(defs.keySet());
        save();
        dirty = usedDirty = true;
    }

    private void save() {
        JsonObject o = new JsonObject(), values = new JsonObject();
        o.add("defs", definitions());
        saved.forEach(values::addProperty);
        o.add("values", values);
        core.store.write(FILE, o);
    }

    JsonArray definitions() {
        JsonArray list = new JsonArray();
        for (Def d : defs.values()) {
            JsonObject j = new JsonObject();
            j.addProperty("name", d.name);
            j.addProperty("about", d.about);
            j.addProperty("default", d.initial);
            j.addProperty("scope", d.global ? "global" : "player");
            list.add(j);
        }
        return list;
    }

    public void provide(String owner, String name, String about, int period, Function<Player, String> value) {
        providers.put(name, new Provider(name, about, owner, Math.max(1, period), false, value));
        usedDirty = true;
    }

    public void provideAll(String owner, String name, String about, int period, Supplier<String> value) {
        providers.put(name, new Provider(name, about, owner, Math.max(1, period), true, p -> value.get()));
        usedDirty = true;
    }

    /** Lo pone un plugin a mano. player null: para todos. value null: se quita. */
    public void push(Player player, String name, String value) {
        Map<String, String> to = player == null ? pushedAll : core.viewer(player).pushed;
        String before = value == null ? to.remove(name) : to.put(name, value);
        if (!Objects.equals(before, value)) dirty = true;
    }

    public Def def(String name) { return defs.get(name); }

    /** Las que se pueden mirar con el comando: las creadas y las de los plugins. */
    public Set<String> known() {
        Set<String> all = new java.util.TreeSet<>(defs.keySet());
        all.addAll(providers.keySet());
        all.addAll(pushedAll.keySet());
        return all;
    }

    /** Las creadas en la interfaz. */
    public Set<String> names() { return defs.keySet(); }

    private NamespacedKey key(String name) { return new NamespacedKey(plugin, "var_" + name.toLowerCase(Locale.ROOT)); }

    /** Cambia una variable creada en la interfaz. false si no existe. */
    public boolean set(Player player, String name, String value) {
        Def d = defs.get(name);
        if (d == null || !d.global && player == null) return false;
        String before = get(player, name);
        if (value.length() > 4000) value = value.substring(0, 4000);
        if (value.equals(before)) return true;
        if (d.global) {
            saved.put(name, value);
            save();
        } else player.getPersistentDataContainer().set(key(name), PersistentDataType.STRING, value);
        dirty = true;
        new GuiVariableChangeEvent(d.global ? null : player, name, before, value).callEvent();
        return true;
    }

    public void change(Player player, String name, String op, String value) {
        String now = Objects.requireNonNullElse(get(player, name), "");
        set(player, name, switch (op) {
            case "add" -> number(parse(now) + parse(value));
            case "toggle" -> now.equals("si") ? "no" : "si";
            default -> value;
        });
    }

    static double parse(String s) {
        try {
            double d = Double.parseDouble(s.trim());
            return Double.isFinite(d) ? d : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static String number(double d) {
        return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.valueOf((long) d) : String.valueOf(Math.round(d * 1000) / 1000d);
    }

    /** El valor para ese jugador, o null si no existe. player null: solo las de todo el server. */
    public String get(Player player, String name) {
        if (player != null) {
            String v = core.viewer(player).pushed.get(name);
            if (v != null) return v;
        }
        String v = pushedAll.get(name);
        if (v != null) return v;
        Def d = defs.get(name);
        if (d != null) {
            if (d.global) return saved.getOrDefault(name, d.initial);
            if (player == null) return d.initial;
            return player.getPersistentDataContainer().getOrDefault(key(name), PersistentDataType.STRING, d.initial);
        }
        Provider p = providers.get(name);
        return p == null || player == null && !p.global ? null : ask(p, player);
    }

    private String ask(Provider p, Player player) {
        try {
            return Objects.requireNonNullElse(p.value.apply(player), "");
        } catch (RuntimeException e) {
            plugin.getLogger().warning("La variable '" + p.name + "' de " + p.owner + " falló: " + e);
            return "";
        }
    }

    /** Las {variables} de un comando o mensaje que resuelve el server. */
    public String fill(Player player, String text) {
        if (text.indexOf('{') < 0) return text;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            int end = text.charAt(i) == '{' ? text.indexOf('}', i) : -1;
            String v = end < 0 ? null : own(player, text.substring(i + 1, end));
            if (v == null) out.append(text.charAt(i));
            else {
                out.append(v);
                i = end;
            }
        }
        return out.toString();
    }

    private String own(Player p, String name) {
        if (p != null) switch (name) {
            case "jugador" -> { return p.getName(); }
            case "uuid" -> { return p.getUniqueId().toString(); }
            case "mundo" -> { return p.getWorld().getName(); }
            case "x" -> { return String.valueOf(p.getLocation().getBlockX()); }
            case "y" -> { return String.valueOf(p.getLocation().getBlockY()); }
            case "z" -> { return String.valueOf(p.getLocation().getBlockZ()); }
            default -> { }
        }
        return NAME.matcher(name).matches() ? get(p, name) : null;
    }

    /** Hay guis nuevas o cambiadas: se vuelve a mirar qué variables usan. */
    void guisChanged() { usedDirty = true; }

    /** Un plugin mandó algo nuevo: si usa variables que nadie usaba, se empiezan a mandar. */
    void look(String text) {
        Set<String> found = new HashSet<>();
        find(text, found);
        if (!found.isEmpty() && noticed.addAll(found) && !used.containsAll(found)) usedDirty = true;
    }

    private void findUsed(Iterable<String> texts) {
        Set<String> found = new HashSet<>(noticed);
        for (String t : texts) find(t, found);
        used = found;
    }

    private void find(String t, Set<String> found) {
        for (int i = t.indexOf('{'); i >= 0; i = t.indexOf('{', i + 1)) {
            int j = i + 1;
            while (j < t.length() && j - i < 50 && (Character.isLetterOrDigit(t.charAt(j)) || "_.-".indexOf(t.charAt(j)) >= 0)) j++;
            if (j == i + 1) continue;
            String name = t.substring(i + 1, j);
            if (providers.containsKey(name) || defs.containsKey(name)) found.add(name);
        }
    }

    void tick() {
        tick++;
        if (usedDirty) {
            usedDirty = false;
            dirty = true;
            findUsed(core.texts());
        }
        boolean poll = tick % POLL_TICKS == 0;
        if (!poll && !dirty) return;
        boolean all = dirty;
        dirty = false;
        Map<String, String> shared = new HashMap<>();
        for (String name : used) {
            Provider p = providers.get(name);
            if (p != null && p.global && !defs.containsKey(name) && (all || due(p))) shared.put(name, ask(p, null));
        }
        for (Viewer v : core.viewers()) if (v.protocol >= 2) update(v, all, shared);
    }

    private boolean due(Provider p) { return tick % Math.max(POLL_TICKS, p.period / POLL_TICKS * POLL_TICKS) == 0; }

    private void update(Viewer v, boolean all, Map<String, String> shared) {
        JsonObject diff = new JsonObject();
        for (String name : used) {
            if (v.pushed.containsKey(name) || pushedAll.containsKey(name)) continue;
            Provider p = defs.containsKey(name) ? null : providers.get(name);
            if (p == null) { if (all) put(v, diff, name, get(v.player, name)); }
            else if (p.global) { if (shared.containsKey(name)) put(v, diff, name, shared.get(name)); }
            else if (all || due(p)) put(v, diff, name, ask(p, v.player));
        }
        if (all) {
            pushedAll.forEach((k, x) -> { if (!v.pushed.containsKey(k)) put(v, diff, k, x); });
            v.pushed.forEach((k, x) -> put(v, diff, k, x));
            for (var it = v.sentVars.keySet().iterator(); it.hasNext(); ) {
                String k = it.next();
                if (used.contains(k) || pushedAll.containsKey(k) || v.pushed.containsKey(k)) continue;
                diff.add(k, JsonNull.INSTANCE);
                it.remove();
            }
        }
        if (diff.isEmpty()) return;
        JsonObject o = new JsonObject();
        o.add("vars", diff);
        core.sync().send(v.player, "vars", o);
    }

    private static void put(Viewer v, JsonObject diff, String name, String value) {
        if (value == null || value.equals(v.sentVars.put(name, value))) return;
        diff.addProperty(name, value);
    }

    /** Un jugador acaba de avisar que tiene el mod: se le manda todo. */
    void restart(Viewer v) {
        v.sentVars.clear();
        JsonObject o = new JsonObject();
        o.addProperty("reset", true);
        core.sync().send(v.player, "vars", o);
        update(v, true, sharedNow());
    }

    private Map<String, String> sharedNow() {
        Map<String, String> m = new HashMap<>();
        for (String n : used) {
            Provider p = providers.get(n);
            if (p != null && p.global) m.put(n, ask(p, null));
        }
        return m;
    }

    /** Para la lista de variables de la interfaz. */
    JsonArray catalog(Player player) {
        JsonArray list = new JsonArray();
        for (Provider p : providers.values()) {
            if (defs.containsKey(p.name)) continue;
            list.add(entry(p.name, p.about, p.owner, ask(p, p.global ? null : player)));
        }
        Map<String, String> pushed = new LinkedHashMap<>(pushedAll);
        pushed.putAll(core.viewer(player).pushed);
        pushed.forEach((k, x) -> { if (!providers.containsKey(k)) list.add(entry(k, "Puesta por un plugin", "Plugin", x)); });
        return list;
    }

    private static JsonObject entry(String name, String about, String owner, String value) {
        JsonObject o = new JsonObject();
        o.addProperty("name", name);
        o.addProperty("about", about);
        o.addProperty("source", owner);
        o.addProperty("value", value.length() > 2000 ? value.substring(0, 2000) : value);
        return o;
    }
}
