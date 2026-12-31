package com.crissyjuanxd.viciontguiplugin.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Las filas de un ranking. Cada una tiene un id (para que el mod sepa quién subió y quién bajó) y los datos que lea
 * su diseño: {puesto}, {nombre}, {valor}, {yo} y cualquier otro. Se manda con setVar(player, "mi_top", filas.build()).
 */
public final class GuiRanking {
    private final JsonArray rows = new JsonArray();

    public static GuiRanking create() { return new GuiRanking(); }

    public final class Row {
        private final JsonObject json = new JsonObject();

        /** El número que se lee en {puesto}. Sin ponerlo, es el orden en que se agregó. */
        public Row place(int place) { json.addProperty("puesto", place); return this; }

        /** En qué hueco se dibuja, contando desde 0. Sin ponerlo, van una debajo de otra. */
        public Row slot(double slot) { json.addProperty("slot", slot); return this; }

        public Row value(Object value) { return set("valor", value); }

        public Row me(boolean me) { return set("yo", me ? "si" : "no"); }

        public Row set(String key, Object value) { json.addProperty(key, String.valueOf(value)); return this; }

        public GuiRanking done() { return GuiRanking.this; }
    }

    public Row row(String id) { return row(id, id); }

    public Row row(String id, String name) {
        Row r = new Row();
        r.json.addProperty("id", id);
        r.json.addProperty("nombre", name);
        rows.add(r.json);
        return r;
    }

    public String build() { return rows.toString(); }

    /** Cómo se ve: un objeto "ranking" para una gui. entries es la variable con las filas, por ejemplo "{mi_top}". */
    public static GuiElementBuilder element(String id, String entries, int rowWidth, int rowHeight, int rowStep, int maxRows, GuiElementBuilder... row) {
        JsonArray list = new JsonArray();
        for (GuiElementBuilder e : row) list.add(e.build());
        return GuiElementBuilder.create(id, "ranking").set("entries", entries).set("row_width", rowWidth).set("row_height", rowHeight)
                .set("row_step", rowStep).set("max_rows", maxRows).set("row", list);
    }

    /** Las formas de cambiar de puesto. */
    public static List<String> changes() { return new ArrayList<>(List.of("slide", "arc", "jump", "fade", "flip", "step", "none")); }
}
