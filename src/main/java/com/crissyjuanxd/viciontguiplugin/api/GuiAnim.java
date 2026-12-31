package com.crissyjuanxd.viciontguiplugin.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Una de las animaciones del mod, o varias juntas: GuiAnim.of("fade", "slide_up").duration(400).easing("back").
 * <ul>
 * <li>Entrar y salir: fade, zoom, grow, shrink, slide_up, slide_down, slide_left, slide_right, drop, pop, spin, swing, flip, unfold, stretch, shake, blink, flash</li>
 * <li>Desde fuera de la pantalla: edge_left, edge_right, edge_up, edge_down</li>
 * <li>En reposo: float, sway, pulse, heart, spin, swing, blink, breathe, shake, bounce, orbit, jelly, glow</li>
 * <li>Con el cursor y al pulsar: grow, shrink, lift, push, right, tilt, shake, glow, fade, pulse</li>
 * <li>Curvas: linear, smooth, soft, in, in_out, back, elastic, bounce, push</li>
 * </ul>
 */
public final class GuiAnim {
    private final JsonObject json = new JsonObject();

    private GuiAnim(String... types) {
        JsonArray list = new JsonArray();
        for (String t : types) list.add(t);
        json.add("type", list);
    }

    public static GuiAnim of(String... types) { return new GuiAnim(types); }

    /** Lo que dura, en milisegundos. */
    public GuiAnim duration(int ms) { json.addProperty("duration", ms); return this; }

    public GuiAnim delay(int ms) { json.addProperty("delay", ms); return this; }

    public GuiAnim easing(String easing) { json.addProperty("easing", easing); return this; }

    /** Desde cuán lejos llega, en las que se deslizan. */
    public GuiAnim distance(float distance) { json.addProperty("distance", distance); return this; }

    public GuiAnim speed(float speed) { json.addProperty("speed", speed); return this; }

    public GuiAnim strength(float strength) { json.addProperty("strength", strength); return this; }

    public JsonObject build() { return json; }
}
