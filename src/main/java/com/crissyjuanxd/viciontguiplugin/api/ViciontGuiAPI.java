package com.crissyjuanxd.viciontguiplugin.api;

import com.crissyjuanxd.viciontguiplugin.core.GuiCore;
import com.crissyjuanxd.viciontguiplugin.core.Slots;
import com.crissyjuanxd.viciontguiplugin.network.GuiChannel;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class ViciontGuiAPI {

    private static GuiChannel channel;
    private static GuiCore core;

    private static final Map<String, GuiActionListener> globalListeners = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, GuiActionListener>> sessionListeners = new ConcurrentHashMap<>();
    // Para acciones con id dinámico, ej: "view_item_<id>", "toggle_<id>"
    private static final List<Map.Entry<String, GuiActionListener>> prefixListeners = new CopyOnWriteArrayList<>();

    private ViciontGuiAPI() {}

    public static void init(GuiChannel ch) { channel = ch; }

    public static void init(GuiCore c) { core = c; }

    // ---------- Enviar GUIs ----------

    /** Abre una pantalla normal (equivalente a target=screen en el JSON). */
    public static void openScreen(Player player, GuiBuilder gui) {
        core.show(player, gui.guiId(), gui.buildJson(), GuiCore.Kind.SCREEN);
    }

    /** Actualiza una pantalla ya abierta con datos nuevos (sin cerrar/reabrir del lado del jugador). */
    public static void updateScreen(Player player, GuiBuilder gui) {
        core.show(player, gui.guiId(), gui.buildJson(), GuiCore.Kind.UPDATE);
    }

    public static void closeScreen(Player player, String guiId) {
        core.closeScreen(player, guiId);
    }

    /** Agrega o actualiza una gui que va encima de algo (hud, inventory u over). Si no cambió nada, no se manda. */
    public static void setOverlay(Player player, GuiBuilder gui) {
        core.show(player, gui.guiId(), gui.buildJson(), GuiCore.Kind.OVERLAY);
    }

    public static void removeOverlay(Player player, String guiId) {
        core.hide(player, guiId);
    }

    /** Un inventario de verdad con diseño propio. Quien no tenga el mod ve un cofre normal con ese título. */
    public static void openInventory(Player player, GuiBuilder design, Inventory inventory, Component title) {
        core.openInventory(player, design.guiId(), design.buildJson(), inventory, title);
    }

    /** Abre una gui por su id: una creada en la interfaz del mod o una registrada con opener. */
    public static boolean open(Player player, String guiId) { return core.open(player, guiId, null); }

    /** Igual, dándole valores a sus {variables} solo para esta vez. */
    public static boolean open(Player player, String guiId, Map<String, String> vars) { return core.open(player, guiId, vars); }

    /** Avisa de algo que pasó. Salen las guis de la interfaz que esperan ese evento; devuelve cuántas. */
    public static int event(Player player, String event) { return core.triggers.event(player, event, null); }

    public static int event(Player player, String event, Map<String, String> vars) { return core.triggers.event(player, event, vars); }

    /** Presenta un evento a la interfaz del mod, para elegirlo de una lista en "Cuándo sale". Se avisa con {@link #event}. */
    public static void registerEvent(Plugin plugin, String event, String about) { core.event(plugin, event, about); }

    // ---------- Textos en pantalla ----------

    /** Para dejar algo como está al editar un texto. */
    public static final String KEEP = "-";
    public static final int KEEP_INT = Integer.MIN_VALUE;
    public static final long KEEP_DURATION = -1L;

    /** Enseña un texto. Si ya había uno con ese id, sale el nuevo desde el principio. */
    public static void sendText(Player player, GuiText text) { core.sendText(player, text); }

    /**
     * Un texto con lo de siempre. id: con el mismo se reemplaza o se edita; vacío, vale el de su sitio.
     * animation, background y position: ver {@link GuiText}. seconds 0: hasta que se quite.
     */
    public static void sendText(Player player, String id, int size, String animation, String background, int seconds, String position, String text) {
        String own = id == null || id.isEmpty() || id.equals(KEEP) ? position == null || position.isEmpty() ? "center" : position : id;
        sendText(player, GuiText.of(own).size(size).animation(animation).background(background == null || background.isEmpty() ? "#000000" : background).seconds(seconds).position(position).text(text));
    }

    public static void sendText(Player player, String id, int size, String animation, String background, int seconds, String position, Component text) {
        sendText(player, id, size, animation, background, seconds, position, ViciontText.toModFormat(text));
    }

    public static void sendText(Player player, int size, String animation, String background, int seconds, String position, String text) {
        sendText(player, position, size, animation, background, seconds, position, text);
    }

    public static void sendTextAll(String id, int size, String animation, String background, int seconds, String position, String text) {
        for (Player p : Bukkit.getOnlinePlayers()) sendText(p, id, size, animation, background, seconds, position, text);
    }

    public static void sendTextAll(String id, int size, String animation, String background, int seconds, String position, Component text) {
        sendTextAll(id, size, animation, background, seconds, position, ViciontText.toModFormat(text));
    }

    /** Cambia un texto que ya está puesto, sin volver a animar su entrada. Con otra duración, vuelve a contar desde ahora. */
    public static void editText(Player player, String id, int size, String animation, String background, long seconds, String position, String text) {
        core.editText(player, id, seconds >= 0, t -> {
            if (size != KEEP_INT) t.size(size);
            if (animation != null && !animation.equals(KEEP)) t.animation(animation);
            if (background != null && !background.equals(KEEP)) t.background(background);
            if (seconds >= 0) t.seconds(seconds);
            if (position != null && !position.equals(KEEP)) t.position(position);
            if (text != null && !text.equals(KEEP)) t.text(text);
        });
    }

    public static void editText(Player player, String id, int size, String animation, String background, long seconds, String position, Component text) {
        editText(player, id, size, animation, background, seconds, position, ViciontText.toModFormat(text));
    }

    /** Igual, con cualquier cosa de {@link GuiText}. restartTimer: que su duración vuelva a contar desde ahora. */
    public static void editText(Player player, String id, boolean restartTimer, Consumer<GuiText> change) { core.editText(player, id, restartTimer, change); }

    public static void editTextContent(Player player, String id, String text) { core.editText(player, id, false, t -> t.text(text)); }

    public static void editTextContent(Player player, String id, Component text) { editTextContent(player, id, ViciontText.toModFormat(text)); }

    public static void editTextContentAll(String id, String text) { for (Player p : Bukkit.getOnlinePlayers()) editTextContent(p, id, text); }

    public static void editTextContentAll(String id, Component text) { editTextContentAll(id, ViciontText.toModFormat(text)); }

    public static void editTextPos(Player player, String id, String position) { core.editText(player, id, false, t -> t.position(position)); }

    public static void editTextAnimation(Player player, String id, String animation) { core.editText(player, id, false, t -> t.animation(animation)); }

    public static void editTextDuration(Player player, String id, long seconds) { core.editText(player, id, true, t -> t.seconds(seconds)); }

    public static void editTextSize(Player player, String id, int size) { core.editText(player, id, false, t -> t.size(size)); }

    /** Lo quita con su animación de salida. Vale su id o justo lo que dice. */
    public static void removeText(Player player, String idOrText) { core.removeText(player, idOrText); }

    public static void clearTexts(Player player) { core.clearTexts(player); }

    /** Los ids de los textos que tiene puestos. */
    public static Set<String> getActiveTextIds(Player player) { return core.textIds(player); }

    /** Presenta un texto a la interfaz del mod, para poder cambiar su diseño antes de que salga la primera vez. */
    public static GuiRegistration registerText(Plugin plugin, GuiText example) { return register(plugin, GuiText.guiId(example.id())).name("Texto: " + example.id()).sample(p -> example.build()); }

    // ---------- Conectarse con la interfaz del mod ----------

    /** Le pone nombre a una gui en la interfaz y dice cómo se abre o qué ejemplo enseñar. */
    public static GuiRegistration register(Plugin plugin, String guiId) {
        GuiRegistration r = new GuiRegistration(plugin, guiId);
        core.register(r);
        return r;
    }

    /** Lo que ese plugin deja configurar desde la interfaz. */
    public static GuiOptions options(Plugin plugin) { return core.options(plugin); }

    /** Una lista de items del plugin para usarlos en las guis desde la interfaz. */
    public static void items(String group, Supplier<Map<String, ItemStack>> items) { core.items(group, items); }

    /** Un item creado en la interfaz, o null si no existe. */
    public static ItemStack item(String id) { return core.myItems.get(id); }

    // ---------- Variables ----------

    /** Una {variable} por jugador. Se calcula sola cada pocos ticks, solo si alguna gui la usa. */
    public static void variable(Plugin plugin, String name, String about, Function<Player, String> value) { core.variables.provide(plugin.getName(), name, about, 10, value); }

    /** Igual, eligiendo cada cuántos ticks se calcula. */
    public static void variable(Plugin plugin, String name, String about, int periodTicks, Function<Player, String> value) { core.variables.provide(plugin.getName(), name, about, periodTicks, value); }

    /** Una {variable} igual para todos. */
    public static void globalVariable(Plugin plugin, String name, String about, int periodTicks, Supplier<String> value) { core.variables.provideAll(plugin.getName(), name, about, periodTicks, value); }

    /** Pone una variable a mano para un jugador. value null la quita. */
    public static void setVar(Player player, String name, String value) { core.variables.push(player, name, value); }

    /** Pone una variable a mano para todos. */
    public static void setGlobalVar(String name, String value) { core.variables.push(null, name, value); }

    /** El valor de cualquier variable, también las que se crearon en la interfaz del mod. null si no existe. */
    public static String getVar(Player player, String name) { return core.variables.get(player, name); }

    /** Cambia una variable creada en la interfaz (esas guardan su valor). false si no existe. */
    public static boolean changeVar(Player player, String name, String value) { return core.variables.set(player, name, value); }

    // ---------- Ranuras custom ----------

    /** Crea una ranura que no existe en el juego. Se dibuja con un objeto "custom_slot" en cualquier gui. */
    public static Slots.Slot slot(Plugin plugin, String id) { return core.slots.register(plugin, id); }

    public static ItemStack getSlot(Player player, String id) { return core.slots.get(player, id); }

    public static void setSlot(Player player, String id, ItemStack item) { core.slots.set(player, id, item); }

    // ---------- Saber del jugador ----------

    /** 0: sin el mod o todavía entrando; 1: mod viejo; 2: mod de esta versión. */
    public static int protocol(Player player) { return core.protocol(player); }

    public static boolean hasMod(Player player) { return core.protocol(player) > 0; }

    // ---------- Escuchar clicks ----------

    /** Se ejecuta para cualquier jugador que dispare esta acción exacta, en cualquier gui. */
    public static void onAction(String action, GuiActionListener listener) {
        globalListeners.put(action, listener);
    }

    /** Igual que onAction pero por prefijo, para acciones con id dinámico ("view_algo_123"). */
    public static void onActionPrefix(String prefix, GuiActionListener listener) {
        prefixListeners.add(Map.entry(prefix, listener));
    }

    /** Se ejecuta UNA sola vez, solo para el próximo click de ESE jugador con esa acción exacta. */
    public static void onNextAction(Player player, String action, GuiActionListener listener) {
        sessionListeners.computeIfAbsent(player.getUniqueId(), id -> new ConcurrentHashMap<>()).put(action, listener);
    }

    // Llamado internamente por GuiActionChannel cuando llega un click real del cliente
    public static void dispatch(Player player, String guiId, String action) {
        Map<String, GuiActionListener> perPlayer = sessionListeners.get(player.getUniqueId());
        if (perPlayer != null) {
            GuiActionListener oneShot = perPlayer.remove(action);
            if (oneShot != null) { oneShot.onAction(player, guiId, action); return; }
        }

        GuiActionListener global = globalListeners.get(action);
        if (global != null) { global.onAction(player, guiId, action); return; }

        for (Map.Entry<String, GuiActionListener> entry : prefixListeners) {
            if (action.startsWith(entry.getKey())) {
                entry.getValue().onAction(player, guiId, action);
                return;
            }
        }
    }

    public static void clearPlayer(Player player) {
        sessionListeners.remove(player.getUniqueId());
    }
}