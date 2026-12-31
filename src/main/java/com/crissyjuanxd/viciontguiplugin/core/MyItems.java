package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Los items armados en la interfaz del mod: sirven en las guis y también se pueden dar de verdad. */
public final class MyItems {
    static final String FILE = "items.json";

    private final Map<String, JsonObject> items = new LinkedHashMap<>();

    void read(JsonObject file) {
        items.clear();
        for (JsonObject i : J.objects(J.arr(file, "items"))) if (J.has(i, "id")) items.put(J.str(i, "id", ""), i);
    }

    JsonArray json() {
        JsonArray list = new JsonArray();
        items.values().forEach(list::add);
        return list;
    }

    public Set<String> ids() { return items.keySet(); }

    /** El item de verdad, o null si no existe. */
    public ItemStack get(String id) {
        JsonObject i = items.get(id);
        if (i == null || !J.has(i, "stack")) return null;
        JsonObject stack = J.obj(i, "stack").deepCopy();
        if (!stack.has("DataVersion")) stack.addProperty("DataVersion", Bukkit.getUnsafe().getDataVersion());
        return Bukkit.getUnsafe().deserializeItemFromJson(stack);
    }
}
