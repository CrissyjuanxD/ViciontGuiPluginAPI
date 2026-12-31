package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Leer JSON sin romperse si falta algo o viene de otro tipo. */
public final class J {
    private J() {}

    public static boolean has(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull();
    }

    public static String str(JsonObject o, String key, String fallback) {
        return has(o, key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
    }

    public static double num(JsonObject o, String key, double fallback) {
        try {
            return has(o, key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsDouble() : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static int integer(JsonObject o, String key, int fallback) {
        return (int) num(o, key, fallback);
    }

    public static boolean flag(JsonObject o, String key, boolean fallback) {
        return has(o, key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsBoolean() : fallback;
    }

    public static JsonObject obj(JsonObject o, String key) {
        return has(o, key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : new JsonObject();
    }

    public static JsonArray arr(JsonObject o, String key) {
        return has(o, key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    /** Lista de textos: ["a","b"] o solo "a". */
    public static java.util.List<String> list(JsonObject o, String key) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (!has(o, key)) return out;
        if (o.get(key).isJsonPrimitive()) { if (!o.get(key).getAsString().isBlank()) out.add(o.get(key).getAsString()); }
        else if (o.get(key).isJsonArray()) for (JsonElement e : o.getAsJsonArray(key)) if (e.isJsonPrimitive()) out.add(e.getAsString());
        return out;
    }

    public static JsonObject parse(String s) {
        try {
            JsonElement e = JsonParser.parseString(s);
            return e.isJsonObject() ? e.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static Iterable<JsonObject> objects(JsonArray a) {
        java.util.List<JsonObject> out = new java.util.ArrayList<>(a.size());
        for (JsonElement e : a) if (e.isJsonObject()) out.add(e.getAsJsonObject());
        return out;
    }
}
