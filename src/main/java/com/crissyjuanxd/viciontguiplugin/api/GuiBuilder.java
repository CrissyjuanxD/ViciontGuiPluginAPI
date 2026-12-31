package com.crissyjuanxd.viciontguiplugin.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class GuiBuilder {
    private final String guiId;
    private String target;
    private String backgroundTexture;
    private int bgWidth;
    private int bgHeight;
    private int bgTexWidth;
    private int bgTexHeight;
    private boolean fixedScale = false;
    private final List<JsonObject> elements = new ArrayList<>();
    private final JsonObject extra = new JsonObject();

    private String openSound;
    private float openPitch = 1.0f;
    private float openVolume = 1.0f;
    private String closeSound;
    private float closePitch = 1.0f;
    private float closeVolume = 1.0f;

    private GuiBuilder(String guiId) {
        this.guiId = guiId;
    }

    public static GuiBuilder create(String guiId) {
        return new GuiBuilder(guiId);
    }

    public GuiBuilder target(GuiTarget target) {
        this.target = target != null && target != GuiTarget.SCREEN ? target.name().toLowerCase() : null;
        return this;
    }

    public GuiBuilder fixedScale(boolean fixedScale) {
        this.fixedScale = fixedScale;
        return this;
    }

    public GuiBuilder background(String texture, int width, int height) {
        return this.background(texture, width, height, width, height);
    }

    public GuiBuilder background(String texture, int width, int height, int texWidth, int texHeight) {
        this.backgroundTexture = texture;
        this.bgWidth = width;
        this.bgHeight = height;
        this.bgTexWidth = texWidth;
        this.bgTexHeight = texHeight;
        return this;
    }

    public GuiBuilder openSound(String sound, float pitch, float volume) {
        this.openSound = sound;
        this.openPitch = pitch;
        this.openVolume = volume;
        return this;
    }

    public GuiBuilder closeSound(String sound, float pitch, float volume) {
        this.closeSound = sound;
        this.closePitch = pitch;
        this.closeVolume = volume;
        return this;
    }

    public GuiBuilder element(GuiElementBuilder element) {
        this.elements.add(element.build());
        return this;
    }

    // ---------- Versión 2 ----------

    /** Cualquier ajuste de la gui por su nombre en el JSON: textos, números, si/no o JSON. */
    public GuiBuilder set(String key, Object value) {
        extra.add(key, json(value));
        return this;
    }

    static JsonElement json(Object value) {
        return switch (value) {
            case null -> JsonNull.INSTANCE;
            case JsonElement e -> e;
            case Number n -> new JsonPrimitive(n);
            case Boolean b -> new JsonPrimitive(b);
            case GuiAnim a -> a.build();
            case GuiStep a -> a.build();
            case Iterable<?> list -> {
                JsonArray a = new JsonArray();
                for (Object o : list) a.add(json(o));
                yield a;
            }
            default -> new JsonPrimitive(String.valueOf(value));
        };
    }

    /** Tamaño: "game" sigue la escala de cada jugador, "fixed" ocupa siempre lo mismo, "fit" además se achica si no cabe, "pixel" exacto. */
    public GuiBuilder scaleMode(String mode) { return set("scale_mode", mode); }

    /** Mueve la gui entera. */
    public GuiBuilder offset(int x, int y) { return set("x", x).set("y", y); }

    public GuiBuilder scale(float scale) { return set("scale", scale); }

    public GuiBuilder opacity(float opacity) { return set("opacity", opacity); }

    /** El oscurecido de detrás, "#AARRGGBB". */
    public GuiBuilder dim(String color) { return set("dim", color); }

    public GuiBuilder blur(boolean blur) { return set("blur", blur); }

    public GuiBuilder enter(GuiAnim anim) { return set("enter", anim); }

    public GuiBuilder exit(GuiAnim anim) { return set("exit", anim); }

    /** Milisegundos entre la entrada de un objeto y la del siguiente. */
    public GuiBuilder stagger(int ms) { return set("stagger", ms); }

    /** Solo se ve si se cumple: "{vida} < 6 && {mundo} == the_nether". */
    public GuiBuilder showIf(String condition) { return set("show_if", condition); }

    /** Una variable propia de esta gui; sus botones la pueden cambiar. */
    public GuiBuilder var(String name, Object value) {
        JsonObject vars = extra.has("vars") ? extra.getAsJsonObject("vars") : new JsonObject();
        vars.addProperty(name, String.valueOf(value));
        extra.add("vars", vars);
        return this;
    }

    /** Encima de qué pantallas va: "inventory", "chest" (cualquier cofre), "chest_small", "chest_big", "anvil", "furnace", "containers" (todos los inventarios)... */
    public GuiBuilder over(String... screens) {
        target(GuiTarget.OVER);
        return set("screens", List.of(screens));
    }

    /** Detrás de los items y las ranuras, en vez de delante. */
    public GuiBuilder behind() { return set("layer", "back"); }

    /** Partes del HUD del juego que se ocultan mientras está puesta: "health", "food", "armor", "xp", "hotbar"... */
    public GuiBuilder hideHud(String... parts) { return set("hide_hud", List.of(parts)); }

    /** En el HUD o encima de una pantalla: se quita sola a los segundos que diga, contando su animación de salida. */
    public GuiBuilder seconds(double seconds) { return set("seconds", seconds); }

    /** En el HUD: las que lleven el mismo nombre se ponen una debajo de otra en vez de taparse. */
    public GuiBuilder stack(String name) { return set("stack", name); }

    /** Une objetos: después cada uno dice element.group("id"). Lo que se cambie aquí vale para todos juntos. */
    public GuiBuilder group(String id, GuiElementBuilder settings) {
        JsonArray groups = extra.has("groups") ? extra.getAsJsonArray("groups") : new JsonArray();
        JsonObject g = settings == null ? new JsonObject() : settings.build();
        g.addProperty("id", id);
        g.remove("type");
        groups.add(g);
        extra.add("groups", groups);
        return this;
    }

    public String guiId() {
        return this.guiId;
    }

    public String buildJson() {
        JsonObject root = new JsonObject();
        root.addProperty("gui_id", this.guiId);
        if (this.target != null) {
            root.addProperty("target", this.target);
        }

        if (this.fixedScale) {
            root.addProperty("fixed_scale", true);
        }

        if (this.openSound != null) {
            root.addProperty("open_sound", this.openSound);
            root.addProperty("open_pitch", this.openPitch);
            root.addProperty("open_volume", this.openVolume);
        }
        if (this.closeSound != null) {
            root.addProperty("close_sound", this.closeSound);
            root.addProperty("close_pitch", this.closePitch);
            root.addProperty("close_volume", this.closeVolume);
        }

        if (this.backgroundTexture != null) {
            JsonObject bg = new JsonObject();
            bg.addProperty("texture", this.backgroundTexture);
            bg.addProperty("width", this.bgWidth);
            bg.addProperty("height", this.bgHeight);
            bg.addProperty("texture_width", this.bgTexWidth);
            bg.addProperty("texture_height", this.bgTexHeight);
            root.add("background", bg);
        }

        JsonArray arr = new JsonArray();
        Objects.requireNonNull(arr);
        this.elements.forEach(arr::add);
        root.add("elements", arr);
        extra.entrySet().forEach(e -> root.add(e.getKey(), e.getValue()));
        return root.toString();
    }
}