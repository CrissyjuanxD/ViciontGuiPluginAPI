package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Una gui creada en la interfaz del mod: su diseño, cuándo sale y, si es un inventario, cómo guarda los items. */
public final class GuiDef {
    public final String id, name, about, author;
    public final boolean enabled;
    public final JsonObject gui, inventory;
    public final List<JsonObject> when = new ArrayList<>();
    /** Como se le manda a los jugadores: sin lo que solo debe saber el server. */
    final String raw;
    final boolean personal;

    public GuiDef(JsonObject o) {
        id = J.str(o, "id", "");
        name = J.str(o, "name", id);
        about = J.str(o, "about", "");
        author = J.str(o, "author", "");
        enabled = J.flag(o, "enabled", true);
        gui = J.obj(o, "gui");
        gui.addProperty("gui_id", id);
        inventory = J.obj(o, "inventory");
        for (JsonObject w : J.objects(J.arr(o, "when"))) when.add(w);
        raw = strip(gui).toString();
        personal = raw.contains("\"permission\"");
    }

    public String target() { return J.str(gui, "target", "screen"); }

    public boolean overlay() {
        return switch (target()) { case "hud", "inventory", "over" -> true; default -> false; };
    }

    public boolean container() { return target().equals("container"); }

    /** Rediseña una pantalla del juego en vez de abrirse por su cuenta. */
    public boolean replaces() { return container() && !J.list(gui, "replace").isEmpty(); }

    public JsonObject save() {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("name", name);
        if (!about.isEmpty()) o.addProperty("about", about);
        if (!author.isEmpty()) o.addProperty("author", author);
        o.addProperty("enabled", enabled);
        JsonArray w = new JsonArray();
        when.forEach(w::add);
        o.add("when", w);
        if (!inventory.isEmpty()) o.add("inventory", inventory);
        o.add("gui", gui);
        return o;
    }

    /** Los comandos de consola no viajan al cliente: allí solo llega que ese botón hace algo en el server. */
    static JsonObject strip(JsonObject gui) {
        JsonObject out = gui.deepCopy();
        for (JsonObject e : J.objects(J.arr(out, "elements")))
            for (String key : new String[]{"on_click", "on_right_click"})
                for (JsonObject step : J.objects(J.arr(e, key)))
                    if (J.str(step, "do", "").equals("console")) step.remove("value");
        return out;
    }

    static JsonObject element(JsonObject gui, String id) {
        for (JsonObject e : J.objects(J.arr(gui, "elements"))) if (id.equals(J.str(e, "id", ""))) return e;
        return null;
    }
}
