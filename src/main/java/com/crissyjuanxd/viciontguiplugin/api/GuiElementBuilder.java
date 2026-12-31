package com.crissyjuanxd.viciontguiplugin.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class GuiElementBuilder {
    private final JsonObject json = new JsonObject();
    private final List<JsonObject> tooltip = new ArrayList<>();
    private JsonArray richMessage;
    private String textAlign = "center";

    private GuiElementBuilder() {}

    public static GuiElementBuilder create(String id, String type) {
        GuiElementBuilder b = new GuiElementBuilder();
        b.json.addProperty("id", id);
        b.json.addProperty("type", type);
        return b;
    }

    public static GuiElementBuilder button(String id, String texture, String action) {
        GuiElementBuilder b = create(id, "custom_button").texture(texture);
        if (action != null) b.action(action);
        return b;
    }

    public static GuiElementBuilder itemSlot(String id, String frameTexture, String itemId) {
        return create(id, "item_slot").texture(frameTexture).itemId(itemId);
    }

    public static GuiElementBuilder image(String id, String texture) {
        return create(id, "image").texture(texture);
    }

    public static GuiElementBuilder invisibleButton(String id, String action) {
        return create(id, "invisible_button").action(action);
    }

    public static GuiElementBuilder text(String id, String text, String color, float scale, boolean bold) {
        return create(id, "text").textContent(text, color, scale, bold);
    }

    public static GuiElementBuilder richText(String id, JsonArray message, int maxWidth, Integer maxHeight, String color) {
        return create(id, "rich_text").richMessage(message, maxWidth, maxHeight, color);
    }

    public static GuiElementBuilder entity(String id, String entityId, String entityName, int entityScale) {
        return create(id, "entity").entityData(entityId, entityName, entityScale);
    }

    /** texture: la barra vacía; progressTexture: la llena. Con null, la barra es de color. progress va de 0 a 1. */
    public static GuiElementBuilder progressBar(String id, String backgroundTexture, String progressTexture, float progress) {
        GuiElementBuilder b = create(id, "progress_bar");
        if (backgroundTexture != null) b.texture(backgroundTexture);
        if (progressTexture != null) b.progressTexture(progressTexture);
        return b.progress(progress);
    }

    public GuiElementBuilder hoverSound(String sound, float pitch, float volume) {
        this.json.addProperty("hover_sound", sound);
        this.json.addProperty("hover_pitch", pitch);
        this.json.addProperty("hover_volume", volume);
        return this;
    }

    public GuiElementBuilder clickSound(String sound, float pitch, float volume) {
        this.json.addProperty("click_sound", sound);
        this.json.addProperty("click_pitch", pitch);
        this.json.addProperty("click_volume", volume);
        return this;
    }

    public GuiElementBuilder anchor(String anchor) {
        this.json.addProperty("anchor", anchor);
        return this;
    }

    public GuiElementBuilder position(int x, int y) {
        this.json.addProperty("x", x);
        this.json.addProperty("y", y);
        return this;
    }

    public GuiElementBuilder animSpeed(float speed) {
        this.json.addProperty("anim_speed", speed);
        return this;
    }

    public GuiElementBuilder size(int width, int height) {
        this.json.addProperty("width", width);
        this.json.addProperty("height", height);
        return this;
    }

    public GuiElementBuilder textureSize(int texWidth, int texHeight) {
        this.json.addProperty("texture_width", texWidth);
        this.json.addProperty("texture_height", texHeight);
        return this;
    }

    public GuiElementBuilder texture(String texture) {
        this.json.addProperty("texture", texture);
        return this;
    }

    public GuiElementBuilder progressTexture(String texture) {
        this.json.addProperty("progress_texture", texture);
        return this;
    }

    public GuiElementBuilder progress(float progress) {
        this.json.addProperty("progress", Float.isNaN(progress) ? 0f : Math.clamp(progress, 0f, 1f));
        return this;
    }

    public GuiElementBuilder progress(double current, double max) {
        return progress(max <= 0 ? 0f : (float) (current / max));
    }

    public GuiElementBuilder direction(ProgressDirection direction) {
        this.json.addProperty("direction", direction.jsonName());
        return this;
    }

    /** La parte de la textura que es la barra: lo de fuera se ve siempre. */
    public GuiElementBuilder fillArea(int x, int y, int width, int height) {
        this.json.addProperty("fill_x", x);
        this.json.addProperty("fill_y", y);
        this.json.addProperty("fill_width", width);
        this.json.addProperty("fill_height", height);
        return this;
    }

    /** Qué tan rápido llega al valor nuevo; 0 es de golpe. */
    public GuiElementBuilder progressSpeed(float speed) {
        this.json.addProperty("progress_speed", speed);
        return this;
    }

    public GuiElementBuilder action(String action) {
        this.json.addProperty("action", action);
        return this;
    }

    public GuiElementBuilder itemId(String itemId) {
        this.json.addProperty("item_id", itemId);
        return this;
    }

    public GuiElementBuilder customModelData(int cmd) {
        this.json.addProperty("custom_model_data", cmd);
        return this;
    }

    public GuiElementBuilder scale(float scale) {
        this.json.addProperty("scale", scale);
        return this;
    }

    public GuiElementBuilder outline(boolean outline) {
        this.json.addProperty("outline", outline);
        return this;
    }

    public GuiElementBuilder entityData(String entityId, String entityName, int scale) {
        this.json.addProperty("entity_id", entityId);
        if (entityName != null) this.json.addProperty("entity_name", entityName);
        this.json.addProperty("entity_scale", scale);
        return this;
    }

    public GuiElementBuilder textContent(String text, String color, float scale, boolean bold) {
        this.json.addProperty("text", text);
        this.json.addProperty("color", color);
        this.json.addProperty("scale", scale);
        this.json.addProperty("bold", bold);
        return this;
    }

    public GuiElementBuilder textAlign(String align) {
        this.textAlign = align;
        return this;
    }

    public GuiElementBuilder richMessage(JsonArray message, int maxWidth, Integer maxHeight, String color) {
        this.richMessage = message;
        this.json.addProperty("max_width", maxWidth);
        if (maxHeight != null) this.json.addProperty("max_height", maxHeight);
        if (color != null) this.json.addProperty("color", color);
        return this;
    }

    public GuiElementBuilder tooltipLine(String text, String color, boolean bold) {
        JsonObject line = new JsonObject();
        line.addProperty("text", text);
        line.addProperty("color", color);
        line.addProperty("bold", bold);
        this.tooltip.add(line);
        return this;
    }

    // ---------- Versión 2 ----------

    /** Cualquier ajuste del objeto por su nombre en el JSON: textos, números, si/no, listas o JSON. */
    public GuiElementBuilder set(String key, Object value) {
        json.add(key, GuiBuilder.json(value));
        return this;
    }

    /** Un item tal cual es, con su nombre, lore, modelo y encantamientos. */
    public static GuiElementBuilder item(String id, ItemStack item) { return create(id, "item").item(item); }

    /** Un rectángulo de color, con borde y esquinas redondas si se quiere. */
    public static GuiElementBuilder rect(String id, String color) { return create(id, "rect").set("color", color); }

    /** La cara de un jugador, por nombre o "{jugador}". */
    public static GuiElementBuilder head(String id, String player) { return create(id, "head").set("player", player); }

    /** El cuerpo de un jugador, con su skin y lo que lleva puesto. */
    public static GuiElementBuilder player(String id, String player, int scale) { return create(id, "player").set("player", player).set("entity_scale", scale); }

    /** Una barra que lee una variable: progress es una cuenta de 0 a 1, como "{vida} / {vida_max}". */
    public static GuiElementBuilder progressBar(String id, String texture, String fillTexture, String progress, ProgressDirection direction) {
        return progressBar(id, texture, fillTexture, 0f).set("progress", progress).direction(direction);
    }

    /** Un aro que se llena como un reloj, desde arriba. */
    public static GuiElementBuilder ringBar(String id, String progress, String color, int size, float width) {
        return progressBar(id, null, null, 0f).set("progress", progress).set("shape", "ring").set("ring_width", width).set("color", color).size(size, size);
    }

    /** Barra: el color de la parte vacía. */
    public GuiElementBuilder emptyColor(String color) { return set("empty_color", color); }

    /** Barra: lo que se acaba de perder se queda un momento con este color. */
    public GuiElementBuilder ghost(String color, int delayMs) { return set("ghost_color", color).set("ghost_delay", delayMs); }

    /** Barra: cambia de color según lo llena que esté, de vacía a llena. */
    public GuiElementBuilder valueColors(String... colors) { return set("value_colors", List.of(colors)); }

    /** Barra: partida en trozos. snap: solo se llena de trozo en trozo. */
    public GuiElementBuilder segments(int parts, float gap, boolean snap) { return set("segments", parts).set("segment_gap", gap).set("segment_snap", snap); }

    /** Barra: "shine" (un brillo que la recorre) o "stripes" (rayas que avanzan). */
    public GuiElementBuilder barEffect(String effect) { return set("bar_effect", effect); }

    /** Barra: cómo reacciona al bajar y al subir, con las animaciones de cursor (shake, glow, grow...). */
    public GuiElementBuilder reactions(GuiAnim down, GuiAnim up) {
        if (down != null) set("on_down", down);
        return up == null ? this : set("on_up", up);
    }

    /** Barra: lo que hace sin parar cuando baja de at (de 0 a 1), con las animaciones en reposo. */
    public GuiElementBuilder low(float at, GuiAnim anim) { return set("low_at", at).set("low_anim", anim); }

    /** Barra que el jugador arrastra: cambia esa variable de la gui entre min y max. Al soltar corre su onClick. */
    public GuiElementBuilder drag(String variable, double min, double max, double step) {
        return set("drag_var", variable).set("drag_min", min).set("drag_max", max).set("drag_step", step);
    }

    /** Ranuras de verdad en un inventario custom. from: "container", "player", "hotbar", "armor", "offhand", "craft" o "craft_result". */
    public static GuiElementBuilder slots(String id, String from, int first, int columns, int rows) {
        return create(id, "slots").set("inventory", from).set("first_slot", first).set("columns", columns).set("rows", rows);
    }

    /** Una ranura propia, de las que se crean con ViciontGuiAPI.slot. */
    public static GuiElementBuilder customSlot(String id, String slotId) { return create(id, "custom_slot").set("slot_id", slotId); }

    public GuiElementBuilder item(ItemStack item) {
        if (item != null && !item.isEmpty()) json.add("item", Bukkit.getUnsafe().serializeItemAsJson(item));
        return this;
    }

    /** Qué se lee al pasar el cursor por el item: "none", "name", "lore" o "full" (con todas sus propiedades). */
    public GuiElementBuilder itemTooltip(String mode) { return set("item_tooltip", mode); }

    /** Cambia el nombre del item solo en la gui. */
    public GuiElementBuilder itemName(String name) { return set("item_name", name); }

    /** Cambia el lore del item solo en la gui. */
    public GuiElementBuilder itemLore(String... lines) { return set("item_lore", List.of(lines)); }

    public GuiElementBuilder opacity(float opacity) { return set("opacity", opacity); }

    /** En grados. */
    public GuiElementBuilder rotation(float degrees) { return set("rotation", degrees); }

    /** Tiñe la textura, "#RRGGBB". */
    public GuiElementBuilder tint(String color) { return set("tint", color); }

    /** De qué punto del objeto se mide su posición; de fábrica, del centro. */
    public GuiElementBuilder pivot(String pivot) { return set("pivot", pivot); }

    /** Posición con porcentajes o cuentas: "50%", "{vida} * 4". */
    public GuiElementBuilder position(String x, String y) { return set("x", x).set("y", y); }

    /** Tamaño con porcentajes o cuentas. */
    public GuiElementBuilder size(String width, String height) { return set("width", width).set("height", height); }

    /** Estira la textura sin deformar sus bordes, que miden esos píxeles. */
    public GuiElementBuilder slice(int border) { return set("slice", border); }

    public GuiElementBuilder hoverTexture(String texture) { return set("hover_texture", texture); }

    public GuiElementBuilder enter(GuiAnim anim) { return set("enter", anim); }

    public GuiElementBuilder exit(GuiAnim anim) { return set("exit", anim); }

    public GuiElementBuilder idle(GuiAnim anim) { return set("idle", anim); }

    public GuiElementBuilder hover(GuiAnim anim) { return set("hover", anim); }

    public GuiElementBuilder press(GuiAnim anim) { return set("press", anim); }

    /** Cómo viaja cuando cambia de sitio. */
    public GuiElementBuilder move(GuiAnim anim) { return set("move", anim); }

    /** El borde de las letras: "normal", "plain", "xp", "thick", "glow", "long" o "block". */
    public GuiElementBuilder letterStyle(String style) { return set("style", style); }

    /** Efectos de las letras: "rainbow", "gradient", "gradient_move", "pulse", "wave", "typewriter"... Se pueden mezclar. */
    public GuiElementBuilder effects(String... effects) { return set("effects", List.of(effects)); }

    /** Los colores del degradado. */
    public GuiElementBuilder colors(String... colors) { return set("colors", List.of(colors)); }

    /** El último número del texto corre del valor viejo al nuevo. */
    public GuiElementBuilder count(boolean count) { return set("count", count); }

    public GuiElementBuilder showIf(String condition) { return set("show_if", condition); }

    /** Un texto con su fondo, que crece solo con lo que diga. El formato es el de {@link GuiText}. */
    public static GuiElementBuilder textBox(String id, String text) { return create(id, "text_box").set("text", text); }

    /** La fuente del texto: "minecraft:uniform", "minecraft:alt" o cualquiera del texture pack (assets/x/font/y.json es "x:y"). */
    public GuiElementBuilder font(String font) { return set("font", font); }

    /** Una zona que se desplaza: lo que se meta en ella con inside(id) y no quepa se baja con la rueda. */
    public static GuiElementBuilder scrollArea(String id, int width, int height) { return create(id, "scroll").size(width, height); }

    /** Mete este objeto en una zona que se desplaza. Su sitio se da igual que siempre, como si la zona no recortara nada. */
    public GuiElementBuilder inside(String scrollArea) { return set("scroll_in", scrollArea); }

    /** Si la zona lleva su barra al lado. Sin ella se sigue bajando con la rueda. */
    public GuiElementBuilder scrollBar(boolean shown) { return set("bar", shown); }

    /** Color de la barra, del carril y grosor. */
    public GuiElementBuilder scrollBar(String color, String back, int size) { return set("bar", true).set("bar_color", color).set("bar_back", back).set("bar_size", size); }

    /** Texturas de la barra y del carril. border: los píxeles del borde que no se deforman. */
    public GuiElementBuilder scrollBarTextures(String bar, String back, int border) { return set("bar", true).set("bar_texture", bar).set("bar_back_texture", back).set("bar_slice", border); }

    /** Que salte de fila en fila en vez de ir suave. Para slots, 18. */
    public GuiElementBuilder scrollStep(int step) { return set("step", step); }

    /** Que se desplace hacia los lados. */
    public GuiElementBuilder sideways() { return set("direction", "horizontal"); }

    /** Que empiece por el final y se quede ahí al llegar algo nuevo, como un chat. */
    public GuiElementBuilder fromEnd() { return set("start", "end"); }

    public GuiElementBuilder group(String group) { return set("group", group); }

    /** Lo que pasa con el clic derecho. */
    public GuiElementBuilder rightAction(String action) { return set("right_action", action); }

    public GuiElementBuilder onClick(GuiStep... steps) { return set("on_click", List.of(steps)); }

    public GuiElementBuilder onRightClick(GuiStep... steps) { return set("on_right_click", List.of(steps)); }

    /** Segundos entre un clic y otro; los cuenta el server. */
    public GuiElementBuilder cooldown(double seconds) { return set("cooldown", seconds); }

    public JsonObject build() {
        if (!this.tooltip.isEmpty()) {
            JsonArray arr = new JsonArray();
            this.tooltip.forEach(arr::add);
            this.json.add("tooltip", arr);
        }

        if (this.richMessage != null) {
            this.json.add("message", this.richMessage);
        }

        if (this.json.has("type") && this.json.get("type").getAsString().equals("text")) {
            this.json.addProperty("text_align", this.textAlign);
        }

        return this.json;
    }
}