package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.GuiOptions;
import com.crissyjuanxd.viciontguiplugin.api.GuiRegistration;
import com.crissyjuanxd.viciontguiplugin.api.GuiText;
import com.crissyjuanxd.viciontguiplugin.api.ViciontGuiAPI;
import com.crissyjuanxd.viciontguiplugin.api.event.GuiCloseEvent;
import com.crissyjuanxd.viciontguiplugin.api.event.GuiEditEvent;
import com.crissyjuanxd.viciontguiplugin.network.GuiChannel;
import com.crissyjuanxd.viciontguiplugin.network.SyncChannel;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * El centro del plugin. Por aquí pasa toda gui que se le manda a un jugador: las que arman otros plugins, con los
 * cambios de la interfaz puestos encima, y las creadas en la interfaz.
 */
public final class GuiCore implements Listener {
    public static final String PERMISSION = "viciontguis.editor";
    public static final Pattern ID = Pattern.compile("[a-z0-9_\\-]{1,48}");
    private static final Pattern UUID_IN_ID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    /** FRESH: como OVERLAY, pero sale desde el principio aunque ya estuviera puesta. */
    public enum Kind { SCREEN, UPDATE, OVERLAY, FRESH }

    /** Una gui de otro plugin tal como la mandó la última vez, para poder editarla. */
    record Seen(String raw, String plugin) {}

    private final Plugin plugin;
    private final GuiChannel channel;
    private final SyncChannel sync;
    final Store store;
    private final Map<UUID, Viewer> viewers = new ConcurrentHashMap<>();
    final Map<String, GuiDef> created = new LinkedHashMap<>();
    private final Map<String, JsonObject> overrides = new ConcurrentHashMap<>();
    private final Map<String, Seen> seen = new ConcurrentHashMap<>();
    private final Map<String, Seen> seenOnDisk = new ConcurrentHashMap<>();
    final Map<String, GuiRegistration> registered = new ConcurrentHashMap<>();
    final Map<String, GuiOptions> options = new LinkedHashMap<>();
    private final Map<String, String[]> prepared = new ConcurrentHashMap<>();
    /** Mientras se le pide a un plugin que arme su gui para el editor, no se le manda a nadie. */
    private Map<String, String> capture;

    public final Variables variables;
    public final Slots slots;
    public final Inventories inventories;
    public final Triggers triggers;
    public final Keys keys;
    public final MyItems myItems = new MyItems();
    private final Clicks clicks;
    private final Editor editor;

    public GuiCore(Plugin plugin, GuiChannel channel) {
        this.plugin = plugin;
        this.channel = channel;
        store = new Store(plugin);
        sync = new SyncChannel(plugin, this);
        loadGuis();
        variables = new Variables(plugin, this);
        slots = new Slots(plugin, this);
        inventories = new Inventories(plugin, this);
        triggers = new Triggers(plugin, this);
        keys = new Keys(this);
        myItems.read(store.read(MyItems.FILE));
        clicks = new Clicks(plugin, this);
        editor = new Editor(plugin, this);
        for (Listener l : new Listener[]{this, slots, inventories, triggers}) Bukkit.getPluginManager().registerEvents(l, plugin);
        triggers.commands();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    private long tick;

    private void tick() {
        variables.tick();
        if (++tick % 20 == 0) for (Viewer v : viewers.values()) if (v.protocol >= 2 && v.editor != canEdit(v.player)) sendState(v);
        if (tick % 10 == 0) for (Viewer v : viewers.values()) expire(v);
        if (tick % 6000 == 0) saveSeen();
    }

    private void loadGuis() {
        created.clear();
        overrides.clear();
        store.readAll("guis").forEach((file, o) -> {
            GuiDef d = new GuiDef(o);
            if (ID.matcher(d.id).matches()) created.put(d.id, d);
            else plugin.getLogger().warning("guis/" + file + ".json no tiene un id válido y no se usa.");
        });
        store.readAll("cambios").forEach((file, o) -> { if (J.has(o, "id")) overrides.put(J.str(o, "id", file), J.obj(o, "changes")); });
        store.readAll("vistas").forEach((file, o) -> { if (J.has(o, "id")) seenOnDisk.put(J.str(o, "id", file), new Seen(J.obj(o, "gui").toString(), J.str(o, "plugin", ""))); });
        seenOnDisk.forEach(seen::putIfAbsent);
    }

    /** Vuelve a leer los archivos, por si alguien los cambió a mano. */
    public void reload() {
        prepared.clear();
        loadGuis();
        variables.load();
        slots.load();
        keys.load();
        myItems.read(store.read(MyItems.FILE));
        for (GuiOptions o : options.values()) o.reload();
        triggers.commands();
        for (Viewer v : viewers.values()) refresh(v);
    }

    public void close() {
        inventories.closeAll();
        saveSeen();
        store.close();
    }

    static String file(String id) { return id.replaceAll("[^a-zA-Z0-9_.\\-]", "+"); }

    private void saveSeen() {
        seen.forEach((id, s) -> {
            if (s.equals(seenOnDisk.put(id, s))) return;
            JsonObject gui = J.parse(s.raw);
            if (gui == null) return;
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
            o.addProperty("plugin", s.plugin);
            o.add("gui", gui);
            store.write("vistas/" + file(id) + ".json", o);
        });
    }

    // ---- Jugadores ----

    public Viewer viewer(Player p) {
        Viewer v = viewers.get(p.getUniqueId());
        if (v == null || v.player != p && p.isOnline()) {
            v = new Viewer(p);
            viewers.put(p.getUniqueId(), v);
        }
        return v;
    }

    public Collection<Viewer> viewers() { return viewers.values(); }

    public SyncChannel sync() { return sync; }

    public boolean canEdit(Player p) { return p.hasPermission(PERMISSION); }

    public int protocol(Player p) {
        int known = viewer(p).protocol;
        return known > 0 ? known : p.getListeningPluginChannels().contains(GuiChannel.CHANNEL) ? 1 : 0;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Viewer v = viewers.remove(event.getPlayer().getUniqueId());
        com.crissyjuanxd.viciontguiplugin.api.ViciontBossBar.removeFromAll(event.getPlayer());
        if (v != null && v.screen != null) new GuiCloseEvent(v.player, v.screen.id()).callEvent();
    }

    /** El mod avisa de sus canales poco después de entrar: lo que se mandó antes se manda ahora. */
    @EventHandler
    public void onChannel(PlayerRegisterChannelEvent event) {
        if (!event.getChannel().equals(GuiChannel.CHANNEL)) return;
        Viewer v = viewer(event.getPlayer());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (v.player.isOnline()) for (Viewer.Shown s : List.copyOf(v.overlays.values())) if (s.sent() == null && !s.over()) overlay(v, s.id(), s.raw());
        });
    }

    private static boolean listens(Player p) { return p.getListeningPluginChannels().contains(GuiChannel.CHANNEL); }

    // ---- Guis de otros plugins ----

    /** Las guis que llevan el uuid de un jugador en su id cuentan como una sola. */
    static String key(String id) {
        return id.length() < 36 ? id : UUID_IN_ID.matcher(id).replaceAll("*");
    }

    public void show(Player p, String id, String raw, Kind kind) {
        String key = key(id);
        Seen s = seen.get(key);
        if (s == null || !s.raw.equals(raw)) {
            seen.put(key, new Seen(raw, s != null && !s.plugin.isEmpty() ? s.plugin : caller()));
            variables.look(raw);
        }
        if (capture != null) {
            capture.put(id, raw);
            return;
        }
        Viewer v = viewer(p);
        if (kind == Kind.OVERLAY || kind == Kind.FRESH) {
            overlay(v, id, raw, kind == Kind.FRESH, false);
            return;
        }
        if (!listens(p)) return;
        String out = prepare(id, raw);
        v.screen = new Viewer.Shown(id, raw, out);
        if (kind == Kind.SCREEN) channel.open(p, id, out);
        else channel.update(p, id, out);
    }

    private void overlay(Viewer v, String id, String raw) { overlay(v, id, raw, false, false); }

    /** fresh: sale desde el principio aunque ya estuviera; again: sigue donde estaba, pero su tiempo vuelve a contar. */
    private void overlay(Viewer v, String id, String raw, boolean fresh, boolean again) {
        String out = created.containsKey(id) ? raw : prepare(id, raw);
        Viewer.Shown old = v.overlays.get(id);
        if (old != null && old.over()) old = null;
        double seconds = out.contains("\"seconds\"") ? Math.max(0, J.num(J.parse(out), "seconds", 0)) : 0;
        boolean ready = listens(v.player);
        if (old != null && !fresh && !again && out.equals(old.sent())) {
            v.overlays.put(id, new Viewer.Shown(id, raw, out, old.run(), old.timer(), old.seconds(), old.until()));
            return;
        }
        // Con tiempo, el mod podría tenerla todavía yéndose: con otro número sabe que es una nueva
        int run = fresh || old == null && seconds > 0 ? ++v.runs : old == null ? 0 : old.run(), timer = again ? ++v.runs : old == null || fresh ? 0 : old.timer();
        long until = seconds <= 0 ? 0 : old == null || fresh || again || old.seconds() != seconds ? System.currentTimeMillis() + Math.round(seconds * 1000) : old.until();
        v.overlays.put(id, new Viewer.Shown(id, raw, ready ? out : null, run, timer, seconds, until));
        if (!ready) return;
        int end = out.lastIndexOf('}');
        channel.open(v.player, id, run == 0 && timer == 0 || end < 0 ? out : out.substring(0, end) + ",\"run\":" + run + ",\"timer\":" + timer + "}");
    }

    /** Las que cumplieron su tiempo: el mod nuevo las quita solo, al viejo hay que decírselo. */
    private void expire(Viewer v) {
        for (Viewer.Shown s : v.overlays.values()) {
            if (!s.over() || !v.overlays.remove(s.id(), s)) continue;
            v.texts.values().removeIf(t -> GuiText.guiId(t.id()).equals(s.id()));
            if (created.containsKey(s.id())) v.done.add(s.id());
            if (v.protocol < 2 && listens(v.player)) channel.delete(v.player, s.id());
        }
    }

    // ---- Textos ----

    public void sendText(Player p, GuiText t) {
        if (p == null) return;
        if (capture == null) viewer(p).texts.put(t.id(), t.copy());
        show(p, GuiText.guiId(t.id()), t.build().buildJson(), Kind.FRESH);
    }

    public void editText(Player p, String id, boolean again, Consumer<GuiText> change) {
        if (p == null || id == null) return;
        Viewer v = viewer(p);
        GuiText t = v.texts.get(id.trim().toLowerCase(Locale.ROOT));
        String gui = GuiText.guiId(id);
        if (t == null || !v.overlays.containsKey(gui) || v.overlays.get(gui).over()) return;
        change.accept(t);
        String raw = t.build().buildJson();
        Seen s = seen.get(key(gui));
        seen.put(key(gui), new Seen(raw, s == null ? "" : s.plugin));
        variables.look(raw);
        overlay(v, gui, raw, false, again);
    }

    /** Por su id o por lo que dice. */
    public void removeText(Player p, String idOrText) {
        if (p == null || idOrText == null) return;
        Viewer v = viewer(p);
        String id = idOrText.trim().toLowerCase(Locale.ROOT);
        for (GuiText t : List.copyOf(v.texts.values())) if (t.id().equals(id) || t.text().equalsIgnoreCase(idOrText)) {
            v.texts.remove(t.id());
            hide(p, GuiText.guiId(t.id()));
        }
    }

    public void clearTexts(Player p) { for (String id : textIds(p)) removeText(p, id); }

    public Set<String> textIds(Player p) {
        Viewer v = viewer(p);
        Set<String> ids = new LinkedHashSet<>();
        for (GuiText t : v.texts.values()) {
            Viewer.Shown s = v.overlays.get(GuiText.guiId(t.id()));
            if (s != null && !s.over()) ids.add(t.id());
        }
        return ids;
    }

    public void hide(Player p, String id) {
        Viewer v = viewer(p);
        if (v.overlays.remove(id) != null || listens(p)) channel.delete(p, id);
    }

    /** Quita o cierra una gui sin tener que saber de qué tipo es. */
    public void hideAny(Player p, String id) {
        Viewer v = viewer(p);
        GuiDef d = created.get(id);
        if (d != null && d.container() && !d.replaces()) { if (v.layouts.containsKey(id)) p.closeInventory(); }
        else if (v.overlays.containsKey(id)) hide(p, id);
        else closeScreen(p, id);
    }

    /** Las que se pueden abrir por su id. */
    public List<String> openable() {
        List<String> list = new ArrayList<>(created.keySet());
        for (GuiRegistration r : registered.values()) if (r.opener() != null) list.add(r.id);
        return list;
    }

    public void closeScreen(Player p, String id) {
        Viewer v = viewer(p);
        if (v.screen != null && v.screen.id().equals(id)) v.screen = null;
        channel.close(p, id);
    }

    public void openInventory(Player p, String id, String raw, Inventory inventory, Component title) {
        String key = key(id);
        Seen s = seen.get(key);
        if (s == null || !s.raw.equals(raw)) seen.put(key, new Seen(raw, s != null && !s.plugin.isEmpty() ? s.plugin : caller()));
        if (s == null) variables.guisChanged();
        if (capture != null) capture.put(id, raw);
        else inventories.open(p, id, prepare(id, raw), inventory, title);
    }

    /** Le pone los cambios de la interfaz y quita lo que no debe ver el cliente. */
    String prepare(String id, String raw) {
        String key = key(id);
        JsonObject changes = overrides.get(key);
        boolean secret = raw.contains("\"console\"");
        if (Overrides.empty(changes) && !secret) return raw;
        String[] last = prepared.get(key);
        if (last != null && last[0].equals(raw)) return last[1];
        JsonObject gui = J.parse(raw);
        if (gui == null) return raw;
        String out = GuiDef.strip(Overrides.apply(gui, changes)).toString();
        prepared.put(key, new String[]{raw, out});
        return out;
    }

    private String caller() {
        String own = plugin.getName();
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames.map(f -> {
            try {
                return JavaPlugin.getProvidingPlugin(f.getDeclaringClass()).getName();
            } catch (RuntimeException e) {
                return own;
            }
        }).filter(n -> !n.equals(own)).findFirst().orElse(""));
    }

    // ---- Guis creadas en la interfaz ----

    public boolean exists(String id) { return created.containsKey(id) || registered.containsKey(id) || seen.containsKey(id); }

    public GuiDef def(String id) { return created.get(id); }

    /** Abre una gui por su id, sea de un plugin o creada en la interfaz. */
    public boolean open(Player p, String id, Map<String, String> vars) {
        GuiDef d = created.get(id);
        if (d != null) {
            show(p, d, vars, true);
            return true;
        }
        GuiRegistration r = registered.get(id);
        if (r == null || r.opener() == null) return false;
        r.opener().accept(p);
        return true;
    }

    /** again: si es de las que duran un tiempo, vuelve a salir desde el principio. */
    void show(Player p, GuiDef d, Map<String, String> vars, boolean again) {
        String raw = personal(p, d, vars);
        if (d.replaces()) {
            inventories.layout(viewer(p), d.id, raw);
        } else if (d.container()) inventories.open(p, d, raw);
        else if (d.overlay()) overlay(viewer(p), d.id, raw, again && J.num(d.gui, "seconds", 0) > 0, false);
        else if (listens(p)) {
            viewer(p).screen = new Viewer.Shown(d.id, raw, raw);
            channel.open(p, d.id, raw);
        }
    }

    /** Quita los objetos que piden un permiso que el jugador no tiene, y agrega las variables con las que se abrió. */
    private String personal(Player p, GuiDef d, Map<String, String> vars) {
        boolean more = vars != null && !vars.isEmpty();
        if (!d.personal && !more) return d.raw;
        JsonObject gui = J.parse(d.raw);
        JsonArray keep = new JsonArray();
        for (JsonElement e : J.arr(gui, "elements")) if (!e.isJsonObject() || allowed(p, e.getAsJsonObject())) keep.add(e);
        gui.add("elements", keep);
        if (more) {
            JsonObject own = J.obj(gui, "vars");
            vars.forEach(own::addProperty);
            gui.add("vars", own);
        }
        return gui.toString();
    }

    static boolean allowed(Player p, JsonObject o) {
        String permission = J.str(o, "permission", "");
        return permission.isBlank() || p.hasPermission(permission);
    }

    void remove(Viewer v, GuiDef d) {
        if (d.replaces()) inventories.layout(v, d.id, null);
        else if (d.overlay()) { if (v.overlays.containsKey(d.id)) hide(v.player, d.id); }
        else if (d.container()) inventories.changed(d.id);
        else if (v.screen != null && v.screen.id().equals(d.id)) closeScreen(v.player, d.id);
    }

    /** El JSON completo de lo que un jugador está viendo, con lo que el cliente no recibe. null si no la está viendo. */
    JsonObject shownTo(Viewer v, String id) {
        GuiDef d = created.get(id);
        if (d != null) return d.container() ? v.layouts.containsKey(id) ? d.gui : null : v.overlays.containsKey(id) || v.screen != null && v.screen.id().equals(id) ? d.gui : null;
        Viewer.Shown s = v.screen != null && v.screen.id().equals(id) ? v.screen : v.overlays.get(id);
        if (s == null) return null;
        JsonObject raw = J.parse(s.raw());
        return raw == null ? null : Overrides.apply(raw, overrides.get(key(id)));
    }

    // ---- Cambios desde la interfaz ----

    void save(Player by, GuiDef d) {
        GuiDef old = created.put(d.id, d);
        if (old != null) store.trash("guis/" + d.id + ".json");
        store.write("guis/" + d.id + ".json", d.save());
        apply(old, d);
        new GuiEditEvent(by, d.id, old == null ? GuiEditEvent.Change.CREATED : GuiEditEvent.Change.CHANGED).callEvent();
    }

    private void apply(GuiDef old, GuiDef d) {
        variables.guisChanged();
        triggers.commands();
        for (Viewer v : viewers.values()) {
            v.done.remove(d.id);
            boolean open = v.screen != null && v.screen.id().equals(d.id), over = v.overlays.containsKey(d.id);
            if (old != null && (!d.enabled || !old.target().equals(d.target()) || old.replaces() != d.replaces())) {
                remove(v, old);
                open = over = false;
            }
            if (!d.enabled) continue;
            if (open && !d.overlay() && !d.container()) {
                String raw = personal(v.player, d, null);
                v.screen = new Viewer.Shown(d.id, raw, raw);
                channel.update(v.player, d.id, raw);
            } else if (over && d.overlay()) overlay(v, d.id, personal(v.player, d, null));
            else if (d.container() && v.layouts.containsKey(d.id)) inventories.layout(v, d.id, personal(v.player, d, null));
            triggers.always(v);
        }
    }

    void delete(Player by, GuiDef d) {
        created.remove(d.id);
        store.trash("guis/" + d.id + ".json");
        store.delete("guis/" + d.id + ".json");
        for (Viewer v : viewers.values()) remove(v, d);
        triggers.commands();
        variables.guisChanged();
        new GuiEditEvent(by, d.id, GuiEditEvent.Change.DELETED).callEvent();
    }

    JsonObject overridesOf(String id) { return overrides.get(key(id)); }

    /** changes vacío: la gui vuelve a ser como la hizo su plugin. */
    void override(Player by, String id, JsonObject changes) {
        String key = key(id), path = "cambios/" + file(key) + ".json";
        store.trash(path);
        prepared.remove(key);
        if (Overrides.empty(changes)) {
            overrides.remove(key);
            store.delete(path);
        } else {
            overrides.put(key, changes);
            JsonObject o = new JsonObject();
            o.addProperty("id", key);
            o.add("changes", changes);
            store.write(path, o);
        }
        variables.guisChanged();
        for (Viewer v : viewers.values()) {
            for (Viewer.Shown s : List.copyOf(v.overlays.values())) if (key(s.id()).equals(key)) overlay(v, s.id(), s.raw());
            Viewer.Shown s = v.screen;
            if (s == null || !key(s.id()).equals(key)) continue;
            String out = prepare(s.id(), s.raw());
            v.screen = new Viewer.Shown(s.id(), s.raw(), out);
            channel.update(v.player, s.id(), out);
        }
        new GuiEditEvent(by, id, Overrides.empty(changes) ? GuiEditEvent.Change.RESET : GuiEditEvent.Change.CHANGED).callEvent();
    }

    Map<String, Seen> seen() { return seen; }

    void forget(String id) {
        seen.remove(id);
        seenOnDisk.remove(id);
        store.delete("vistas/" + file(id) + ".json");
    }

    /** La gui de un plugin como la arma ahora mismo para ese jugador, o la última que mandó. */
    JsonObject original(Player p, String id) {
        GuiRegistration r = registered.get(id);
        if (r != null) {
            Map<String, String> got = new LinkedHashMap<>();
            capture = got;
            try {
                if (r.sample() != null) {
                    var sample = r.sample().apply(p);
                    if (sample != null) got.put(id, sample.buildJson());
                } else if (r.opener() != null) r.opener().accept(p);
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "No se pudo preparar '" + id + "' para la interfaz", e);
            } finally {
                capture = null;
            }
            JsonObject now = got.containsKey(id) ? J.parse(got.get(id)) : null;
            if (now != null) return now;
        }
        Seen s = seen.get(id);
        return s == null ? null : J.parse(s.raw);
    }

    /** Todo lo que puede llevar {variables}. */
    List<String> texts() {
        List<String> all = new ArrayList<>();
        for (GuiDef d : created.values()) all.add(d.raw);
        for (JsonObject o : overrides.values()) all.add(o.toString());
        for (Seen s : seen.values()) all.add(s.raw);
        for (GuiRegistration r : registered.values()) if (r.sample() != null && !seen.containsKey(r.id)) {
            try {
                var b = r.sample().apply(null);
                if (b != null) all.add(b.buildJson());
            } catch (RuntimeException ignored) {
                // Ese ejemplo necesita un jugador; ya se mirará cuando se mande de verdad
            }
        }
        return all;
    }

    // ---- Mensajes del mod ----

    public void receive(Viewer v, String type, JsonObject o) {
        switch (type) {
            case "hello" -> hello(v, Math.max(1, J.integer(o, "protocol", 1)));
            case "closed" -> {
                String id = J.str(o, "gui", "");
                if (v.screen == null || !v.screen.id().equals(id)) return;
                v.screen = null;
                new GuiCloseEvent(v.player, id).callEvent();
            }
            case "key" -> keys.press(v, J.str(o, "id", ""));
            case "click" -> clicks.click(v, o);
            case "slot_click" -> slots.click(v.player, J.str(o, "slot", ""), J.integer(o, "button", 0), J.flag(o, "shift", false), J.flag(o, "screen", false));
            default -> { if (canEdit(v.player)) editor.receive(v, type, o); }
        }
    }

    private void hello(Viewer v, int protocol) {
        v.protocol = protocol;
        if (protocol < 2) return;
        v.layouts.clear();
        sendState(v);
        variables.restart(v);
        slots.sendAll(v);
        triggers.always(v);
        if (!v.joined) {
            v.joined = true;
            triggers.joined(v);
        }
    }

    void sendState(Viewer v) {
        if (v.protocol < 2) return;
        v.editor = canEdit(v.player);
        JsonObject o = new JsonObject();
        o.addProperty("editor", v.editor);
        o.add("keys", keys.forPlayer(v.player));
        sync.send(v.player, "state", o);
    }

    /** Todo de nuevo para un jugador, después de recargar los archivos. */
    private void refresh(Viewer v) {
        if (v.protocol < 2) return;
        sendState(v);
        variables.restart(v);
        slots.sendAll(v);
        for (Viewer.Shown s : List.copyOf(v.overlays.values())) {
            GuiDef d = created.get(s.id());
            if (d == null || !d.overlay()) overlay(v, s.id(), s.raw());
        }
        triggers.always(v);
    }

    public void openEditor(Player p) {
        JsonObject o = new JsonObject();
        sync.send(p, "editor_open", o);
    }

    /** Un botón de cualquier gui con acción de las de siempre. */
    void action(Player p, String gui, String action) { ViciontGuiAPI.dispatch(p, gui, action); }

    // ---- Lo que registran los plugins ----

    public void register(GuiRegistration r) {
        registered.put(r.id, r);
        variables.guisChanged();
    }

    public GuiOptions options(Plugin owner) {
        return options.computeIfAbsent(owner.getName(), n -> new GuiOptions(owner, store));
    }

    final Map<String, Supplier<Map<String, ItemStack>>> items = new LinkedHashMap<>();

    public void items(String group, Supplier<Map<String, ItemStack>> list) { items.put(group, list); }

    record EventInfo(String plugin, String about) {}

    /** Los eventos que un plugin dijo que avisa. */
    final Map<String, EventInfo> events = new TreeMap<>();

    public void event(Plugin owner, String name, String about) { events.put(name, new EventInfo(owner.getName(), about)); }
}
