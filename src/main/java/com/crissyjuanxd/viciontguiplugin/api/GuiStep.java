package com.crissyjuanxd.viciontguiplugin.api;

import com.google.gson.JsonObject;

/** Lo que hace un botón al pulsarlo, sin escribir un onAction. Se pueden poner varios en el mismo botón. */
public final class GuiStep {
    private final JsonObject json = new JsonObject();

    private GuiStep(String kind, String value) {
        json.addProperty("do", kind);
        if (value != null) json.addProperty("value", value);
    }

    /** Abre otra gui por su id. */
    public static GuiStep open(String guiId) { return new GuiStep("open", guiId); }

    public static GuiStep close() { return new GuiStep("close", null); }

    /** Un comando como si lo escribiera el jugador. */
    public static GuiStep command(String command) { return new GuiStep("command", command); }

    /** Un comando desde la consola. El texto no llega nunca al cliente. {jugador} es quien pulsó. */
    public static GuiStep console(String command) { return new GuiStep("console", command); }

    public static GuiStep message(String text) { return new GuiStep("message", text); }

    public static GuiStep actionbar(String text) { return new GuiStep("actionbar", text); }

    public static GuiStep sound(String sound) { return new GuiStep("sound", sound); }

    public static GuiStep copy(String text) { return new GuiStep("copy", text); }

    /** Lanza un GuiClickEvent con ese nombre. */
    public static GuiStep event(String name) { return new GuiStep("event", name); }

    /** Cambia una variable de la propia gui, solo mientras está abierta. op: set, add o toggle. */
    public static GuiStep var(String name, String op, String value) {
        GuiStep s = new GuiStep("var", value);
        s.json.addProperty("name", name);
        s.json.addProperty("op", op);
        return s;
    }

    /** Cambia una variable creada en la interfaz, que se queda guardada. */
    public static GuiStep saveVar(String name, String op, String value) {
        GuiStep s = new GuiStep("set_var", value);
        s.json.addProperty("name", name);
        s.json.addProperty("op", op);
        return s;
    }

    /** Segundos de espera; solo en los que hace el server. */
    public GuiStep delay(double seconds) { json.addProperty("delay", seconds); return this; }

    public JsonObject build() { return json; }
}
