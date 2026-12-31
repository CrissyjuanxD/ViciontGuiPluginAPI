package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.event.GuiClickEvent;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;

/** Lo que hace un botón y no puede hacer el mod solo. Del cliente solo llega qué objeto se tocó. */
final class Clicks {
    private final Plugin plugin;
    private final GuiCore core;

    Clicks(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    void click(Viewer v, JsonObject o) {
        String gui = J.str(o, "gui", ""), id = J.str(o, "element", "");
        JsonObject full = core.shownTo(v, gui);
        JsonObject e = full == null ? null : GuiDef.element(full, id);
        if (e == null || J.flag(e, "disabled", false) || !GuiCore.allowed(v.player, e)) return;
        double wait = J.num(e, "cooldown", 0);
        if (wait > 0) {
            long now = System.currentTimeMillis(), last = v.cooldowns.getOrDefault(gui + "/" + id, 0L);
            if (now - last < wait * 1000) return;
            v.cooldowns.put(gui + "/" + id, now);
        }
        Map<String, String> fields = new HashMap<>();
        for (var f : J.obj(o, "fields").entrySet())
            if (f.getValue().isJsonPrimitive() && fields.size() < 32 && GuiDef.element(full, f.getKey()) != null) fields.put(f.getKey(), cut(f.getValue().getAsString()));
        for (JsonObject step : J.objects(J.arr(e, J.flag(o, "right", false) ? "on_right_click" : "on_click"))) run(v.player, gui, id, step, fields);
    }

    private static String cut(String s) { return s.length() > 256 ? s.substring(0, 256) : s; }

    /** Lo que escribió el jugador entra en un comando de consola sin nada que pueda cambiarlo. */
    private static String safe(String s) {
        return s.replaceAll("[^\\p{L}\\p{N} _.,:;!?¿¡()+*%/\\-]", "").replaceAll("\\s+", " ").trim();
    }

    private String fill(Player p, String text, Map<String, String> fields, boolean command) {
        // Primero las variables: así lo que escriba el jugador no puede traer otras dentro
        String out = core.variables.fill(p, text);
        for (Map.Entry<String, String> f : fields.entrySet())
            out = out.replace("{campo:" + f.getKey() + "}", command ? safe(f.getValue()) : f.getValue().replace('{', '(').replace('}', ')'));
        return out;
    }

    private static Component text(String s) { return LegacyComponentSerializer.builder().character('&').hexColors().build().deserialize(s.replace('§', '&')); }

    private void run(Player p, String gui, String element, JsonObject step, Map<String, String> fields) {
        String kind = J.str(step, "do", ""), value = J.str(step, "value", "");
        int delay = (int) (J.num(step, "delay", 0) * 20);
        if (delay > 0) {
            JsonObject now = step.deepCopy();
            now.remove("delay");
            Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) run(p, gui, element, now, fields); }, delay);
            return;
        }
        switch (kind) {
            case "open" -> core.open(p, value, null);
            case "console" -> {
                String command = fill(p, value, fields, true).trim();
                if (command.startsWith("/")) command = command.substring(1);
                if (!command.isEmpty()) Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            }
            case "message" -> p.sendMessage(text(fill(p, value, fields, false)));
            case "actionbar" -> p.sendActionBar(text(fill(p, value, fields, false)));
            case "title" -> {
                String[] lines = fill(p, value, fields, false).split("\\\\n|\n", 2);
                p.showTitle(Title.title(text(lines[0]), lines.length > 1 ? text(lines[1]) : Component.empty()));
            }
            case "event" -> new GuiClickEvent(p, gui, element, value, fields).callEvent();
            case "action" -> core.action(p, gui, fill(p, value, fields, false));
            case "set_var" -> core.variables.change(p, J.str(step, "name", ""), J.str(step, "op", "set"), fill(p, value, fields, false));
            default -> { }
        }
    }
}
