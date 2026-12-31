package com.crissyjuanxd.viciontguiplugin.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Un texto en pantalla con su fondo, que crece solo con lo que se escriba:
 * <pre>GuiText.of("mision").text("&amp;d&amp;l¡Misión lista!\n&amp;fAbre el menú").position("topright").animation("derecha").background("#2b0047").seconds(8).send(player);</pre>
 * Cada texto tiene un id: con el mismo id se reemplaza, y desde la interfaz del mod se puede cambiar su diseño
 * (tamaño, sitio, fondo, letra, animaciones) sin tocar el plugin; lo que dice lo sigue poniendo el plugin.
 * <p>Formato del texto:
 * <ul>
 * <li>&amp;a, &amp;l, &amp;#RRGGBB colores y estilos; &amp;+ ... &amp;- un brillo que recorre las letras</li>
 * <li>&amp;&lt;arcoiris&gt; ... &amp;&lt;&gt; cualquier efecto o borde de letra en una sola parte; se juntan con +</li>
 * <li>&amp;&lt;fuente=minecraft:alt&gt; ... &amp;&lt;&gt; otra fuente en una sola parte; también fuerza=2, velocidad=0.5 y repetir=3000 para los efectos</li>
 * <li>{img:textura~alto} una imagen en medio del texto, animada si tiene su .mcmeta; {item:id~alto} un item (ver {@link ViciontText})</li>
 * <li>50%palabra más grande desde ahí, -30%palabra más pequeña, 0%palabra normal</li>
 * <li>\n otra línea; [left] [center] [right] [justify] al empezar una línea</li>
 * <li>{variable} cualquier variable de la interfaz; {lang:clave~reserva|dato} traducido (ver {@link ViciontText})</li>
 * </ul>
 */
public final class GuiText {
    /** El id del objeto que lleva el texto, y el de la variable con lo que dice. */
    public static final String ELEMENT = "texto", VARIABLE = "texto";
    private static final String PREFIX = "texto_";
    private static final int EDGE = 5;

    private final String id;
    private String text = "", position = "center";
    private int size;
    private double seconds;
    private GuiAnim enter, exit;
    private JsonObject box = new JsonObject(), root = new JsonObject();
    private Consumer<GuiBuilder> design = g -> {};

    private GuiText(String id) { this.id = clean(id); }

    public static GuiText of(String id) { return new GuiText(id); }

    static String clean(String id) { return id == null ? "" : id.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "_"); }

    /** El id de la gui que lo dibuja, el que sale en la interfaz del mod. */
    public static String guiId(String textId) { return PREFIX + clean(textId); }

    public String id() { return id; }

    public String text() { return text; }

    public double seconds() { return seconds; }

    public GuiText text(String text) { this.text = text == null ? "" : text; return this; }

    public GuiText text(Component text) { return text(ViciontText.toModFormat(text)); }

    /** 0 es lo normal; cada punto lo agranda o achica un poco. También negativo. */
    public GuiText size(int size) { this.size = size; return this; }

    /** Lo que dura en pantalla, con su salida incluida. 0: hasta que se quite. */
    public GuiText seconds(double seconds) { this.seconds = Math.max(0, seconds); return this; }

    /**
     * topleft, topcenter, topright, left, center, right, bottomleft, bottomcenter, bottomright, o "x,y" en porcentaje
     * de la pantalla: "50,20" es centrado y arriba.
     */
    public GuiText position(String position) { this.position = position == null || position.isBlank() ? "center" : position.trim().toLowerCase(Locale.ROOT); return this; }

    /** "#RRGGBB" (algo transparente), "#AARRGGBB", "none", un .png de hudtext, o cualquier textura con su ruta entera. */
    public GuiText background(String background) {
        box.remove("bg_color");
        box.remove("texture");
        String b = background == null ? "" : background.trim();
        if (b.isEmpty() || b.equalsIgnoreCase("none") || b.equalsIgnoreCase("transparent")) return this;
        if (b.toLowerCase(Locale.ROOT).endsWith(".png")) return set("texture", b.indexOf(':') >= 0 ? b : "viciontmedia:textures/hudtext/" + b);
        String hex = b.startsWith("#") ? b.substring(1) : b;
        return set("bg_color", hex.matches("[0-9a-fA-F]{8}") ? "#" + hex : "#8C" + (hex.matches("[0-9a-fA-F]{6}") ? hex : "000000"));
    }

    /** Un fondo degradado de arriba abajo. */
    public GuiText background(String top, String bottom) {
        background(top);
        return set("color2", bottom != null && bottom.matches("#[0-9a-fA-F]{6}") ? "#8C" + bottom.substring(1) : bottom);
    }

    /**
     * Cómo entra y cómo se va: default (solo se desvanece al final), fade, izquierda, derecha, arriba y abajo (desde
     * fuera de la pantalla), none, o cualquiera de las de {@link GuiAnim}, también juntas: "zoom+shake".
     */
    public GuiText animation(String name) {
        switch (name == null ? "" : name.trim().toLowerCase(Locale.ROOT)) {
            case "", "default" -> { enter = null; exit = fade(500); }
            case "fade" -> { enter = fade(1000); exit = fade(1000); }
            case "izquierda", "left" -> edge("left");
            case "derecha", "right" -> edge("right");
            case "arriba", "up", "top" -> edge("up");
            case "abajo", "down", "bottom" -> edge("down");
            case "none", "ninguna" -> enter = exit = null;
            default -> enter = exit = GuiAnim.of(name.trim().toLowerCase(Locale.ROOT).split("\\s*[+,]\\s*"));
        }
        return this;
    }

    private static GuiAnim fade(int ms) { return GuiAnim.of("fade").duration(ms).easing("linear"); }

    private void edge(String side) {
        enter = GuiAnim.of("edge_" + side).duration(600);
        exit = GuiAnim.of("edge_" + side).duration(500);
    }

    public GuiText enter(GuiAnim anim) { enter = anim; return this; }

    public GuiText exit(GuiAnim anim) { exit = anim; return this; }

    /** Lo que hace mientras está puesto. */
    public GuiText idle(GuiAnim anim) { return set("idle", anim); }

    public GuiText color(String color) { return set("color", color); }

    /** left, center, right o justify. */
    public GuiText align(String align) { return set("text_align", align); }

    /** Otra fuente para todo el texto: "minecraft:uniform", "minecraft:alt" o cualquiera del texture pack (assets/x/font/y.json es "x:y"). */
    public GuiText font(String font) { return set("font", font); }

    /** El borde de las letras: "normal", "plain", "xp", "thick", "glow", "long" o "block". */
    public GuiText letterStyle(String style) { return set("style", style); }

    /** Efectos para todas las letras: "rainbow", "gradient", "wave", "typewriter"... */
    public GuiText effects(String... effects) { return set("effects", List.of(effects)); }

    /** Los colores del degradado. */
    public GuiText colors(String... colors) { return set("colors", List.of(colors)); }

    public GuiText border(double width, String color) { return set("border", width).set("border_color", color); }

    public GuiText radius(double radius) { return set("radius", radius); }

    /** Lo que sobra entre el texto y el borde del fondo. */
    public GuiText padding(int sides, int upDown) { return set("padding", sides).set("padding_y", upDown); }

    /** Más allá de este ancho salta de línea solo. */
    public GuiText maxWidth(int width) { return set("max_width", width); }

    public GuiText sound(String sound, float pitch, float volume) {
        root.addProperty("open_sound", sound);
        root.addProperty("open_pitch", pitch);
        root.addProperty("open_volume", volume);
        return this;
    }

    /** Los que lleven el mismo nombre se ponen uno debajo de otro en vez de taparse. */
    public GuiText stack(String name) {
        if (name == null) root.remove("stack");
        else root.addProperty("stack", name);
        return this;
    }

    /** Cualquier otro ajuste del cartel por su nombre en el JSON. */
    public GuiText set(String key, Object value) {
        box.add(key, GuiBuilder.json(value));
        return this;
    }

    /** Para agregarle más cosas: un icono, una barra... */
    public GuiText design(Consumer<GuiBuilder> design) {
        this.design = this.design.andThen(design);
        return this;
    }

    public GuiText copy() {
        GuiText t = new GuiText(id);
        t.text = text;
        t.position = position;
        t.size = size;
        t.seconds = seconds;
        t.enter = enter;
        t.exit = exit;
        t.box = box.deepCopy();
        t.root = root.deepCopy();
        t.design = design;
        return t;
    }

    public GuiBuilder build() {
        GuiBuilder g = GuiBuilder.create(guiId(id)).target(GuiTarget.HUD).scaleMode("fixed").scale(Math.round(Math.max(0.1f, 2.4f + size * 0.15f) / 3.2f * 10000f) / 10000f);
        if (enter != null) g.enter(enter);
        if (exit != null) g.exit(exit);
        if (seconds > 0) g.seconds(seconds);
        for (Map.Entry<String, JsonElement> e : root.entrySet()) g.set(e.getKey(), e.getValue());
        // Lo que dice va aparte del diseño: así, al cambiar el diseño en la interfaz, el plugin sigue poniendo el texto
        g.var(VARIABLE, text);
        GuiElementBuilder e = GuiElementBuilder.create(ELEMENT, "text_box").set("text", "{" + VARIABLE + "}");
        place(e);
        for (Map.Entry<String, JsonElement> s : box.entrySet()) e.set(s.getKey(), s.getValue());
        g.element(e);
        design.accept(g);
        return g;
    }

    private void place(GuiElementBuilder e) {
        int comma = position.indexOf(',');
        if (comma > 0) try {
            double x = Double.parseDouble(position.substring(0, comma).trim()), y = Double.parseDouble(position.substring(comma + 1).trim());
            e.anchor("top_left").pivot("center").position(x + "%", y + "%");
            return;
        } catch (NumberFormatException x) {
            // No eran números: va al centro
        }
        boolean top = position.startsWith("top"), bottom = position.startsWith("bottom"), left = position.endsWith("left"), right = position.endsWith("right");
        String corner = (top ? "top_" : bottom ? "bottom_" : "") + (left ? "left" : right ? "right" : "center");
        e.anchor(corner).pivot(corner).position(left ? EDGE : right ? -EDGE : 0, top ? EDGE : bottom ? -EDGE : 0);
    }

    /** Sale desde el principio, aunque ya hubiera uno con ese id. */
    public void send(Player player) { ViciontGuiAPI.sendText(player, this); }

    public void send(Iterable<? extends Player> players) { for (Player p : players) send(p); }

    public void sendAll() { send(Bukkit.getOnlinePlayers()); }
}
