package com.crissyjuanxd.viciontguiplugin.api;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** Pasa textos y Components al formato de los carteles del mod. */
public final class ViciontText {
    private ViciontText() {}

    /** El nombre de un item, un mob o cualquier clave de idioma, en el idioma de quien lo lee. */
    public static String translatable(String key, String... args) { return translatableWithFallback(key, null, args); }

    /** Igual, con lo que se lee si su juego no tiene esa clave. */
    public static String translatableWithFallback(String key, String fallback, String... args) {
        StringBuilder sb = new StringBuilder("{lang:").append(escape(key));
        if (fallback != null && !fallback.isEmpty()) sb.append('~').append(escape(fallback));
        if (args != null) for (String arg : args) sb.append('|').append(escape(arg));
        return sb.append('}').toString();
    }

    /** Una imagen en medio del texto, del alto que se diga (una letra mide 9). Con su .mcmeta sale animada. */
    public static String image(String texture, int height) { return "{img:" + texture + "~" + height + "}"; }

    /** Un item en medio del texto, con su modelo si es custom. */
    public static String item(ItemStack item, int height) {
        String model = "";
        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta.hasItemModel()) model = "#" + meta.getItemModel();
            else if (meta.hasCustomModelDataComponent() && !meta.getCustomModelDataComponent().getFloats().isEmpty()) model = "#" + Math.round(meta.getCustomModelDataComponent().getFloats().getFirst());
        }
        return "{item:" + item.getType().getKey() + model + "~" + height + "}";
    }

    /** Una parte del texto con efectos: effect("▼", "wave", "fuerza=2"), effect("50", "rainbow", "bounce"). */
    public static String effect(String text, String... effects) { return "&<" + String.join("+", effects) + ">" + text + "&<>"; }

    /** Para meter un texto cualquiera (el nombre de un jugador, lo que escribió alguien) sin que se lea como formato. */
    public static String escape(String literal) {
        if (literal == null || literal.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(literal.length() + 8);
        for (char c : literal.toCharArray()) {
            if ("\\{}|~".indexOf(c) >= 0) sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }

    public static String toModFormat(Component component) {
        if (component == null) return "";
        Writer writer = new Writer(null);
        append(writer, component, Look.PLAIN);
        return writer.out.toString();
    }

    public static String toModFormat(String prefix, Component component) { return (prefix != null ? prefix : "") + toModFormat(component); }

    public static String fromLegacy(String legacy) {
        return legacy == null || legacy.isEmpty() ? "" : toModFormat(LegacyComponentSerializer.legacyAmpersand().deserialize(legacy.replace('§', '&')));
    }

    private static void append(Writer writer, Component c, Look inherited) {
        Look look = inherited.with(c);
        String text = switch (c) {
            case TranslatableComponent t -> null;
            case TextComponent t -> t.content();
            case KeybindComponent k -> k.keybind();
            default -> PlainTextComponentSerializer.plainText().serialize(c.children(List.of()));
        };
        if (c instanceof TranslatableComponent t) translated(writer, t, look);
        else if (!text.isEmpty()) {
            writer.look(look);
            writer.out.append(escape(text));
            // Cada línea empieza sin colores
            if (text.indexOf('\n') >= 0) writer.now = null;
        }
        for (Component child : c.children()) append(writer, child, look);
    }

    private static void translated(Writer writer, TranslatableComponent c, Look look) {
        writer.look(look);
        writer.out.append("{lang:").append(escape(c.key()));
        if (c.fallback() != null && !c.fallback().isEmpty()) writer.out.append('~').append(escape(c.fallback()));
        for (TranslationArgument argument : c.arguments()) {
            Writer sub = new Writer(look);
            append(sub, argument.asComponent(), look);
            sub.look(look);
            writer.out.append('|').append(sub.out);
        }
        writer.out.append('}');
    }

    private static final class Writer {
        final StringBuilder out = new StringBuilder();
        Look now;

        Writer(Look now) { this.now = now; }

        void look(Look look) {
            if (look.equals(now)) return;
            out.append(look.codes());
            now = look;
        }
    }

    private record Look(TextColor color, boolean bold, boolean italic, boolean underline, boolean strike, boolean obfuscated, Key font) {
        static final Look PLAIN = new Look(null, false, false, false, false, false, null);

        Look with(Component c) {
            return new Look(c.color() != null ? c.color() : color, on(c, TextDecoration.BOLD, bold), on(c, TextDecoration.ITALIC, italic),
                    on(c, TextDecoration.UNDERLINED, underline), on(c, TextDecoration.STRIKETHROUGH, strike), on(c, TextDecoration.OBFUSCATED, obfuscated), c.font() != null ? c.font() : font);
        }

        private static boolean on(Component c, TextDecoration d, boolean inherited) {
            return switch (c.decoration(d)) { case TRUE -> true; case FALSE -> false; case NOT_SET -> inherited; };
        }

        String codes() {
            return "&r" + String.format("&#%06X", (color == null ? NamedTextColor.WHITE : color).value()) + (bold ? "&l" : "") + (italic ? "&o" : "")
                    + (underline ? "&n" : "") + (strike ? "&m" : "") + (obfuscated ? "&k" : "") + (font != null ? "&<fuente=" + font.asString() + ">" : "");
        }
    }
}
