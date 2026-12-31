package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Cuándo sale cada gui creada en la interfaz. */
public final class Triggers implements Listener {
    private static final Pattern COMMAND = Pattern.compile("[a-z0-9_\\-]{1,32}");

    private final Plugin plugin;
    private final GuiCore core;
    private final Map<String, GuiCommand> commands = new HashMap<>();

    Triggers(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    private static boolean here(Player p, JsonObject when) {
        List<String> worlds = J.list(when, "worlds");
        return (worlds.isEmpty() || worlds.contains(p.getWorld().getName())) && GuiCore.allowed(p, when);
    }

    /** Deja puestas las que salen siempre y quita las que ya no tocan, por ejemplo al cambiar de mundo. */
    void always(Viewer v) {
        if (v.protocol < 2) return;
        for (GuiDef d : List.copyOf(core.created.values())) {
            if (!d.overlay() && !d.replaces()) continue;
            // Un rediseño no se abre: está siempre, mientras no se le pida otra cosa
            boolean any = d.replaces() && d.when.isEmpty(), on = any;
            for (JsonObject w : d.when) if (J.str(w, "type", "").equals("always")) { any = true; on |= here(v.player, w); }
            if (!any) continue;
            if (on && d.enabled) { if (!v.done.contains(d.id)) core.show(v.player, d, null, false); }
            else core.remove(v, d);
        }
    }

    void joined(Viewer v) { fire(v.player, "join", null, null); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) { if (!event.isCancelled()) fire(event.getPlayer(), "death", null, null); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) { fire(event.getPlayer(), "respawn", null, null); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        always(core.viewer(event.getPlayer()));
        fire(event.getPlayer(), "world", null, null);
    }

    /** Un plugin, un comando o un botón avisan de algo. Devuelve cuántas guis salieron. */
    public int event(Player p, String name, Map<String, String> vars) { return fire(p, "event", name, vars); }

    /** Los eventos que alguna gui espera y los que los plugins dijeron que avisan. */
    public Set<String> events() {
        Set<String> names = new TreeSet<>(core.events.keySet());
        for (GuiDef d : core.created.values()) for (JsonObject w : d.when) if (J.str(w, "type", "").equals("event") && !J.str(w, "event", "").isBlank()) names.add(J.str(w, "event", ""));
        return names;
    }

    private int fire(Player p, String type, String event, Map<String, String> vars) {
        int n = 0;
        for (GuiDef d : List.copyOf(core.created.values())) {
            if (!d.enabled) continue;
            for (JsonObject w : d.when) {
                if (!J.str(w, "type", "").equals(type) || event != null && !event.equalsIgnoreCase(J.str(w, "event", "")) || !here(p, w)) continue;
                if (J.flag(w, "once", false) && !first(p, d.id)) continue;
                n++;
                // Los eventos de muerte y aparición avisan antes de que el jugador esté listo para ver una pantalla
                long wait = Math.max(type.equals("event") ? 0 : 2, Math.round(J.num(w, "delay", 0) * 20));
                if (wait == 0) show(p, d, w, vars);
                else Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) show(p, d, w, vars); }, wait);
                break;
            }
        }
        return n;
    }

    private boolean first(Player p, String id) {
        NamespacedKey k = new NamespacedKey(plugin, "visto_" + id);
        if (p.getPersistentDataContainer().has(k)) return false;
        p.getPersistentDataContainer().set(k, PersistentDataType.BYTE, (byte) 1);
        return true;
    }

    private void show(Player p, GuiDef d, JsonObject when, Map<String, String> vars) {
        GuiDef now = core.created.get(d.id);
        if (now == null || !now.enabled) return;
        core.show(p, now, vars, true);
        double seconds = J.num(when, "duration", 0);
        if (now.container()) return;
        Viewer v = core.viewer(p);
        int turn = v.turns.merge(now.id, 1, Integer::sum);
        if (seconds <= 0) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            // Si en ese rato volvió a salir, manda el último tiempo
            if (!p.isOnline() || v.turns.getOrDefault(now.id, 0) != turn) return;
            if (now.overlay()) { if (v.overlays.containsKey(now.id)) core.hide(p, now.id); }
            else core.closeScreen(p, now.id);
        }, Math.max(1, Math.round(seconds * 20)));
    }

    // ---- Comandos propios de una gui ----

    private void run(Player p, String gui, String command) {
        GuiDef d = core.created.get(gui);
        if (d == null) return;
        JsonObject when = null;
        for (JsonObject w : d.when) if (J.str(w, "type", "").equals("command") && command(w).equals(command) && here(p, w)) when = w;
        if (when == null) {
            p.sendMessage(Component.text("Ese comando no se puede usar en este mundo.", NamedTextColor.RED));
            return;
        }
        // Un HUD sin tiempo se queda: con el mismo comando se quita
        boolean stays = d.overlay() && J.num(when, "duration", 0) <= 0 && J.num(d.gui, "seconds", 0) <= 0;
        if (stays && core.viewer(p).overlays.containsKey(d.id)) core.hide(p, d.id);
        else show(p, d, when, null);
    }

    private static String command(JsonObject when) { return J.str(when, "command", "").trim().toLowerCase(Locale.ROOT).replace("/", ""); }

    private final class GuiCommand extends Command {
        final String gui, permission;

        GuiCommand(String name, String gui, String permission) {
            super(name, "Abre una gui", "/" + name, List.of());
            this.gui = gui;
            this.permission = permission;
            if (!permission.isBlank()) setPermission(permission);
        }

        @Override
        public boolean execute(CommandSender sender, String label, String[] args) {
            if (!testPermission(sender)) return true;
            if (sender instanceof Player p) run(p, gui, getName());
            else sender.sendMessage("Ese comando es para jugadores.");
            return true;
        }
    }

    /** Deja registrados los comandos que piden las guis de ahora. Se puede llamar cuantas veces haga falta. */
    void commands() {
        Map<String, GuiCommand> want = new HashMap<>();
        for (GuiDef d : core.created.values()) {
            if (!d.enabled) continue;
            for (JsonObject w : d.when) {
                String name = command(w);
                if (J.str(w, "type", "").equals("command") && COMMAND.matcher(name).matches()) want.putIfAbsent(name, new GuiCommand(name, d.id, J.str(w, "permission", "")));
            }
        }
        var map = Bukkit.getCommandMap();
        boolean changed = false;
        for (String name : List.copyOf(commands.keySet())) {
            GuiCommand now = commands.get(name), next = want.get(name);
            if (next != null && next.gui.equals(now.gui) && next.permission.equals(now.permission)) {
                want.remove(name);
                continue;
            }
            now.unregister(map);
            map.getKnownCommands().remove(name, now);
            map.getKnownCommands().remove("viciontguis:" + name, now);
            commands.remove(name);
            changed = true;
        }
        for (GuiCommand c : want.values()) {
            if (map.getCommand(c.getName()) != null) {
                plugin.getLogger().warning("La gui '" + c.gui + "' pide el comando /" + c.getName() + ", pero ya es de otro plugin.");
                continue;
            }
            map.register("viciontguis", c);
            commands.put(c.getName(), c);
            changed = true;
        }
        if (changed) for (Player p : Bukkit.getOnlinePlayers()) p.updateCommands();
    }

    /** Si ese nombre lo tiene otro plugin o el juego. */
    boolean taken(String command) {
        return !commands.containsKey(command) && Bukkit.getCommandMap().getCommand(command) != null;
    }
}
