package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.GuiOptions;
import com.crissyjuanxd.viciontguiplugin.api.GuiRegistration;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** La parte del server de la interfaz del mod. Solo recibe mensajes de quien tiene el permiso. */
final class Editor {
    private static final int MAX_GUI = 900_000, MAX_ELEMENTS = 2000;

    private final Plugin plugin;
    private final GuiCore core;

    Editor(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    void receive(Viewer v, String type, JsonObject o) {
        String id = J.str(o, "id", "");
        switch (type) {
            case "editor_request" -> {
                switch (J.str(o, "what", "catalog")) {
                    case "gui" -> gui(v, id);
                    case "items" -> items(v, id);
                    default -> catalog(v);
                }
            }
            case "gui_save" -> save(v, o, id);
            case "gui_delete" -> {
                GuiDef d = core.created.get(id);
                if (d == null) return;
                core.delete(v.player, d);
                done(v, "Se borró \"" + d.name + "\". Queda una copia en la papelera del plugin.");
            }
            case "gui_reset" -> {
                core.override(v.player, id, null);
                v.editing.remove(id);
                done(v, "Volvió a ser como la hizo su plugin.");
            }
            case "gui_forget" -> {
                if (core.registered.containsKey(id)) return;
                core.forget(id);
                catalog(v);
            }
            case "gui_toggle" -> {
                GuiDef d = core.created.get(id);
                if (d == null) return;
                JsonObject s = d.save().deepCopy();
                s.addProperty("enabled", J.flag(o, "enabled", true));
                core.save(v.player, new GuiDef(s));
                catalog(v);
            }
            case "gui_test" -> {
                if (!core.open(v.player, id, null)) notice(v, false, "Esa gui solo la abre su plugin cuando toca.");
            }
            case "options_save" -> {
                GuiOptions options = core.options.get(J.str(o, "plugin", ""));
                if (options == null) return;
                options.apply(v.player, J.obj(o, "values"));
                done(v, "Opciones guardadas.");
            }
            case "keys_save" -> {
                core.keys.define(J.arr(o, "keys").deepCopy());
                done(v, "Teclas guardadas.");
            }
            case "vars_save" -> {
                for (JsonObject d : J.objects(J.arr(o, "vars")))
                    if (!Variables.NAME.matcher(J.str(d, "name", "")).matches()) {
                        notice(v, false, "El nombre \"" + J.str(d, "name", "") + "\" no vale: solo letras, números, punto, guion y _.");
                        return;
                    }
                core.variables.define(J.arr(o, "vars"));
                done(v, "Variables guardadas.");
            }
            case "var_set" -> {
                Variables.Def d = core.variables.def(J.str(o, "name", ""));
                if (d == null) return;
                core.variables.set(v.player, d.name(), J.str(o, "value", ""));
                done(v, d.global() ? "Valor cambiado para todos." : "Valor cambiado para ti.");
            }
            case "slots_save" -> {
                for (JsonObject d : J.objects(J.arr(o, "slots")))
                    if (!Slots.ID.matcher(J.str(d, "id", "")).matches()) {
                        notice(v, false, "El id \"" + J.str(d, "id", "") + "\" no vale: minúsculas, números, guion y _.");
                        return;
                    }
                core.slots.define(J.arr(o, "slots").deepCopy());
                done(v, "Ranuras guardadas.");
            }
            case "items_save" -> {
                JsonObject f = new JsonObject();
                f.add("items", J.arr(o, "items").deepCopy());
                core.store.trash(MyItems.FILE);
                core.store.write(MyItems.FILE, f);
                core.myItems.read(f);
                done(v, "Items guardados.");
            }
            default -> { }
        }
    }

    private void notice(Viewer v, boolean ok, String text) {
        JsonObject o = new JsonObject();
        o.addProperty("ok", ok);
        o.addProperty("text", text);
        core.sync().send(v.player, "notice", o);
    }

    private void done(Viewer v, String text) {
        notice(v, true, text);
        catalog(v);
    }

    private void save(Viewer v, JsonObject o, String id) {
        JsonObject gui = J.obj(o, "gui");
        if (gui.toString().length() > MAX_GUI || J.arr(gui, "elements").size() > MAX_ELEMENTS) {
            notice(v, false, "La gui es demasiado grande para mandarla a los jugadores.");
            return;
        }
        if (J.str(o, "kind", "created").equals("plugin")) {
            JsonObject base = v.editing.get(id);
            if (base == null) base = core.original(v.player, id);
            if (base == null) {
                notice(v, false, "El plugin ya no tiene esa gui.");
                return;
            }
            core.override(v.player, id, Overrides.diff(base, gui, core.overridesOf(id)));
            done(v, "Guardado. Ya lo ven todos.");
            return;
        }
        if (!GuiCore.ID.matcher(id).matches()) {
            notice(v, false, "El id \"" + id + "\" no vale: minúsculas, números, guion y _.");
            return;
        }
        boolean old = core.created.containsKey(id);
        if (!old && core.exists(id) || old && J.flag(o, "new", false)) {
            notice(v, false, "Ya hay una gui con el id \"" + id + "\".");
            return;
        }
        for (JsonObject w : J.objects(J.arr(o, "when"))) {
            String command = J.str(w, "command", "").trim().toLowerCase(Locale.ROOT).replace("/", "");
            if (J.str(w, "type", "").equals("command") && core.triggers.taken(command)) {
                notice(v, false, "El comando /" + command + " ya es de otro plugin. Elige otro.");
                return;
            }
        }
        if (!J.has(o, "author")) o.addProperty("author", v.player.getName());
        core.save(v.player, new GuiDef(o));
        done(v, old ? "Guardado. Ya lo ven todos." : "Gui creada.");
    }

    private void gui(Viewer v, String id) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        GuiDef d = core.created.get(id);
        if (d != null) {
            o.addProperty("kind", "created");
            o.add("def", d.save());
            o.add("gui", d.gui);
        } else {
            JsonObject base = core.original(v.player, id);
            o.addProperty("kind", "plugin");
            if (base != null) {
                v.editing.put(id, base);
                o.add("base", base);
                o.add("gui", Overrides.editable(base, core.overridesOf(id)));
            }
        }
        core.sync().send(v.player, "gui", o);
    }

    private void items(Viewer v, String group) {
        var supplier = core.items.get(group);
        if (supplier == null) return;
        JsonArray list = new JsonArray();
        try {
            for (Map.Entry<String, ItemStack> e : supplier.get().entrySet()) {
                if (e.getValue() == null || e.getValue().isEmpty()) continue;
                JsonObject i = new JsonObject();
                i.addProperty("id", e.getKey());
                i.add("item", Slots.json(e.getValue()));
                list.add(i);
            }
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "No se pudo leer el grupo de items '" + group + "'", e);
        }
        JsonObject o = new JsonObject();
        o.addProperty("group", group);
        o.add("items", list);
        core.sync().send(v.player, "items", o);
    }

    void catalog(Viewer v) {
        Player p = v.player;
        JsonObject o = new JsonObject();
        JsonArray guis = new JsonArray();
        for (GuiDef d : core.created.values()) {
            JsonObject g = entry(d.id, d.name, d.about, "", d.target(), "created");
            g.addProperty("enabled", d.enabled);
            JsonArray when = new JsonArray();
            d.when.forEach(when::add);
            g.add("when", when);
            guis.add(g);
        }
        Map<String, JsonObject> plugins = new TreeMap<>();
        for (GuiRegistration r : core.registered.values()) {
            GuiCore.Seen s = core.seen().get(r.id);
            JsonObject g = entry(r.id, r.name(), r.about(), r.plugin.getName(), s == null ? "screen" : target(s.raw()), "plugin");
            g.addProperty("opener", r.opener() != null);
            plugins.put(r.id, g);
        }
        for (Map.Entry<String, GuiCore.Seen> e : core.seen().entrySet())
            if (!plugins.containsKey(e.getKey())) plugins.put(e.getKey(), entry(e.getKey(), e.getKey(), "", e.getValue().plugin(), target(e.getValue().raw()), "plugin"));
        for (JsonObject g : plugins.values()) {
            g.addProperty("edited", !Overrides.empty(core.overridesOf(J.str(g, "id", ""))));
            guis.add(g);
        }
        o.add("guis", guis);
        o.add("vars", core.variables.catalog(p));
        JsonArray defs = core.variables.definitions();
        for (JsonElement d : defs) d.getAsJsonObject().addProperty("value", core.variables.get(p, J.str(d.getAsJsonObject(), "name", "")));
        o.add("var_defs", defs);
        o.add("keys", core.keys.all());
        o.add("slots", core.slots.catalog());
        JsonArray options = new JsonArray(), groups = new JsonArray(), worlds = new JsonArray();
        core.options.values().forEach(x -> options.add(x.catalog()));
        o.add("options", options);
        core.items.keySet().forEach(groups::add);
        o.add("items", groups);
        o.add("my_items", core.myItems.json());
        for (World w : Bukkit.getWorlds()) worlds.add(w.getName());
        o.add("worlds", worlds);
        JsonArray events = new JsonArray();
        core.events.forEach((name, e) -> {
            JsonObject j = new JsonObject();
            j.addProperty("name", name);
            j.addProperty("about", e.about());
            j.addProperty("source", e.plugin());
            events.add(j);
        });
        o.add("events", events);
        core.sync().send(p, "catalog", o);
    }

    private static JsonObject entry(String id, String name, String about, String source, String target, String kind) {
        JsonObject g = new JsonObject();
        g.addProperty("id", id);
        g.addProperty("name", name);
        g.addProperty("about", about);
        g.addProperty("source", source);
        g.addProperty("target", target);
        g.addProperty("kind", kind);
        return g;
    }

    private static String target(String raw) { return J.str(J.parse(raw), "target", "screen"); }
}
