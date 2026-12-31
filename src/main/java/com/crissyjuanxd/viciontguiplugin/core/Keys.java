package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.event.GuiKeyEvent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.bukkit.entity.Player;

/** Las teclas que abren guis. Se guardan aquí y el mod solo avisa de cuál se pulsó. */
public final class Keys {
    private static final String FILE = "teclas.json";
    /** La tecla que cada jugador cambia en Controles; de fábrica, la G. */
    public static final String MAIN = "main";

    private final GuiCore core;
    private JsonArray keys = new JsonArray();

    Keys(GuiCore core) {
        this.core = core;
        load();
    }

    void load() {
        JsonObject o = core.store.read(FILE);
        if (o != null && o.has("keys")) {
            keys = J.arr(o, "keys");
            return;
        }
        // Sin tocar nada, la G sigue abriendo lo de siempre
        JsonObject main = new JsonObject();
        main.addProperty("id", "principal");
        main.addProperty("name", "Menú principal");
        main.addProperty("key", MAIN);
        main.addProperty("action", "open_main");
        keys = new JsonArray();
        keys.add(main);
    }

    void define(JsonArray list) {
        keys = list;
        JsonObject o = new JsonObject();
        o.add("keys", list);
        core.store.write(FILE, o);
        for (Viewer v : core.viewers()) core.sendState(v);
    }

    JsonArray all() { return keys; }

    JsonArray forPlayer(Player p) {
        JsonArray list = new JsonArray();
        for (JsonObject k : J.objects(keys)) if (GuiCore.allowed(p, k)) list.add(k);
        return list;
    }

    void press(Viewer v, String id) {
        for (JsonObject k : J.objects(keys)) {
            if (!J.str(k, "id", "").equals(id)) continue;
            if (!GuiCore.allowed(v.player, k) || v.player.isDead()) return;
            String gui = J.str(k, "gui", null), action = J.str(k, "action", null);
            if (!new GuiKeyEvent(v.player, id, gui, action).callEvent()) return;
            if (gui != null && !gui.isBlank()) core.open(v.player, gui, null);
            else if (action != null && !action.isBlank()) core.action(v.player, "none", action);
            return;
        }
    }
}
