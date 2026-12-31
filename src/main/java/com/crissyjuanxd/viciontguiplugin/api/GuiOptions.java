package com.crissyjuanxd.viciontguiplugin.api;

import com.crissyjuanxd.viciontguiplugin.api.event.GuiOptionChangeEvent;
import com.crissyjuanxd.viciontguiplugin.core.J;
import com.crissyjuanxd.viciontguiplugin.core.Store;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Lo que un plugin deja configurar desde la interfaz del mod. Se registra una vez al encender y después se lee con
 * flag, number, text... cada vez que haga falta: siempre devuelven el valor de ahora, sin reiniciar nada.
 */
public final class GuiOptions {
    /** type: flag, number, text, choice, color, item, sound o texture. */
    private record Option(String key, String type, String label, String about, String initial, String gui, double min, double max, List<String> choices) {}

    private final Plugin plugin;
    private final Store store;
    private final Map<String, Option> options = new LinkedHashMap<>();
    private final Map<String, String> values = new LinkedHashMap<>();
    private Consumer<String> onChange = k -> {};
    private String gui = "";

    /** Lo crea ViciontGuiAPI.options(plugin). */
    public GuiOptions(Plugin plugin, Store store) {
        this.plugin = plugin;
        this.store = store;
        reload();
    }

    private String file() { return "opciones/" + plugin.getName() + ".json"; }

    public void reload() {
        values.clear();
        JsonObject o = store.read(file());
        if (o != null) for (var e : o.entrySet()) if (e.getValue().isJsonPrimitive()) values.put(e.getKey(), e.getValue().getAsString());
    }

    /** Las opciones que se registren después salen dentro de esa gui en la interfaz. */
    public GuiOptions of(String guiId) { gui = guiId == null ? "" : guiId; return this; }

    private GuiOptions add(String key, String type, String label, String about, String initial, double min, double max, List<String> choices) {
        options.put(key, new Option(key, type, label, about, initial, gui, min, max, choices));
        return this;
    }

    public GuiOptions addFlag(String key, String label, boolean initial, String about) { return add(key, "flag", label, about, String.valueOf(initial), 0, 0, List.of()); }

    public GuiOptions addNumber(String key, String label, double initial, double min, double max, String about) { return add(key, "number", label, about, plain(initial), min, max, List.of()); }

    public GuiOptions addText(String key, String label, String initial, String about) { return add(key, "text", label, about, initial, 0, 0, List.of()); }

    public GuiOptions addChoice(String key, String label, String initial, String about, String... choices) { return add(key, "choice", label, about, initial, 0, 0, List.of(choices)); }

    public GuiOptions addColor(String key, String label, String initial, String about) { return add(key, "color", label, about, initial, 0, 0, List.of()); }

    public GuiOptions addItem(String key, String label, String initial, String about) { return add(key, "item", label, about, initial, 0, 0, List.of()); }

    public GuiOptions addSound(String key, String label, String initial, String about) { return add(key, "sound", label, about, initial, 0, 0, List.of()); }

    public GuiOptions addTexture(String key, String label, String initial, String about) { return add(key, "texture", label, about, initial, 0, 0, List.of()); }

    /** Se llama cada vez que cambia una opción, con su clave: sirve para volver a mandar lo que dependa de ella. */
    public GuiOptions onChange(Consumer<String> listener) { onChange = onChange.andThen(listener); return this; }

    private static String plain(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }

    public String text(String key) {
        Option o = options.get(key);
        return values.getOrDefault(key, o == null ? "" : o.initial);
    }

    public boolean flag(String key) { return Boolean.parseBoolean(text(key)); }

    public double number(String key) {
        try {
            return Double.parseDouble(text(key));
        } catch (NumberFormatException e) {
            Option o = options.get(key);
            return o == null ? 0 : Double.parseDouble(o.initial);
        }
    }

    public int integer(String key) { return (int) Math.round(number(key)); }

    public void set(String key, String value) { set(null, key, value); }

    /** player: quien lo cambió en la interfaz, o null. */
    public boolean set(Player player, String key, String value) {
        Option o = options.get(key);
        if (o == null || value == null) return false;
        value = switch (o.type) {
            case "flag" -> String.valueOf(Boolean.parseBoolean(value));
            case "number" -> {
                try {
                    yield plain(Math.clamp(Double.parseDouble(value.trim().replace(',', '.')), o.min, o.max));
                } catch (NumberFormatException e) {
                    yield null;
                }
            }
            case "choice" -> o.choices.contains(value) ? value : null;
            default -> value.length() > 4000 ? null : value;
        };
        if (value == null) return false;
        if (value.equals(text(key))) return true;
        if (value.equals(o.initial)) values.remove(key);
        else values.put(key, value);
        JsonObject out = new JsonObject();
        values.forEach(out::addProperty);
        store.write(file(), out);
        try {
            onChange.accept(key);
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Error al aplicar la opción '" + key + "'", e);
        }
        new GuiOptionChangeEvent(player, plugin.getName(), key, value).callEvent();
        return true;
    }

    public JsonObject catalog() {
        JsonObject out = new JsonObject();
        out.addProperty("plugin", plugin.getName());
        JsonArray list = new JsonArray();
        for (Option o : options.values()) {
            JsonObject j = new JsonObject();
            j.addProperty("key", o.key);
            j.addProperty("type", o.type);
            j.addProperty("label", o.label);
            j.addProperty("about", o.about);
            j.addProperty("default", o.initial);
            j.addProperty("value", text(o.key));
            if (!o.gui.isEmpty()) j.addProperty("gui", o.gui);
            if (o.type.equals("number")) {
                j.addProperty("min", o.min);
                j.addProperty("max", o.max);
            }
            if (!o.choices.isEmpty()) {
                JsonArray c = new JsonArray();
                o.choices.forEach(c::add);
                j.add("choices", c);
            }
            list.add(j);
        }
        out.add("options", list);
        return out;
    }

    /** Lo que se lee de un JSON que llega de la interfaz: {clave: valor}. */
    public void apply(Player player, JsonObject changes) {
        for (String key : List.copyOf(changes.keySet())) set(player, key, J.str(changes, key, null));
    }
}
