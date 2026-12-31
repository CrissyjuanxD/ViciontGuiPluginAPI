package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.event.GuiSlotChangeEvent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Ranuras que no existen en el juego: un anillo, una mochila, lo que haga falta. El item se guarda en el jugador y
 * todo lo decide el server; el mod solo dibuja lo que hay.
 */
public final class Slots implements Listener {
    private static final String FILE = "ranuras.json";
    public static final Pattern ID = Pattern.compile("[a-z0-9_\\-]{1,32}");

    public static final class Slot {
        public final String id, owner;
        String name;
        int max = 64;
        boolean keep;
        Predicate<ItemStack> accepts = i -> true;
        JsonObject json;

        Slot(String id, String owner) {
            this.id = id;
            this.owner = owner;
            name = id;
        }

        public Slot name(String name) { this.name = name; return this; }

        /** Cuántos items caben. */
        public Slot max(int max) { this.max = Math.max(1, max); return this; }

        /** Al morir se queda con el jugador en vez de caer al suelo. */
        public Slot keepOnDeath(boolean keep) { this.keep = keep; return this; }

        /** Qué items deja poner. */
        public Slot accepts(Predicate<ItemStack> accepts) { this.accepts = accepts; return this; }
    }

    private final Plugin plugin;
    private final GuiCore core;
    private final Map<String, Slot> fromPlugins = new LinkedHashMap<>(), created = new LinkedHashMap<>();

    Slots(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
        load();
    }

    void load() {
        created.clear();
        read(J.arr(core.store.read(FILE), "slots"));
    }

    void define(JsonArray list) {
        created.clear();
        read(list);
        JsonObject o = new JsonObject();
        o.add("slots", list);
        core.store.write(FILE, o);
        for (Viewer v : core.viewers()) sendAll(v);
    }

    private void read(JsonArray list) {
        for (JsonObject j : J.objects(list)) {
            String id = J.str(j, "id", "").toLowerCase(Locale.ROOT);
            if (!ID.matcher(id).matches()) continue;
            List<String> filter = J.list(j, "accepts");
            Slot s = new Slot(id, "").name(J.str(j, "name", id)).max(J.integer(j, "max", 64)).keepOnDeath(J.flag(j, "keep", false));
            s.json = j;
            if (!filter.isEmpty()) s.accepts = i -> filter.stream().anyMatch(f -> matches(i, f));
            created.put(id, s);
        }
    }

    /** "minecraft:diamond", "#minecraft:swords", o "nombre:Anillo" para los que contienen eso en el nombre. */
    static boolean matches(ItemStack item, String filter) {
        filter = filter.trim();
        if (filter.startsWith("nombre:")) {
            String name = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(item.effectiveName());
            return name.toLowerCase(Locale.ROOT).contains(filter.substring(7).trim().toLowerCase(Locale.ROOT));
        }
        if (filter.startsWith("#")) {
            NamespacedKey k = NamespacedKey.fromString(filter.substring(1));
            Tag<Material> tag = k == null ? null : Bukkit.getTag(Tag.REGISTRY_ITEMS, k, Material.class);
            return tag != null && tag.isTagged(item.getType());
        }
        NamespacedKey k = NamespacedKey.fromString(filter.toLowerCase(Locale.ROOT));
        return item.getType().getKey().equals(k);
    }

    public Slot register(Plugin owner, String id) {
        if (!ID.matcher(id).matches()) throw new IllegalArgumentException("Id de ranura no válido: " + id);
        Slot s = new Slot(id, owner.getName());
        fromPlugins.put(id, s);
        return s;
    }

    public Slot slot(String id) {
        Slot s = created.get(id);
        return s != null ? s : fromPlugins.get(id);
    }

    private Map<String, Slot> all() {
        Map<String, Slot> m = new LinkedHashMap<>(fromPlugins);
        m.putAll(created);
        return m;
    }

    JsonArray catalog() {
        JsonArray list = new JsonArray();
        for (Slot s : all().values()) {
            JsonObject j = s.json != null ? s.json.deepCopy() : new JsonObject();
            j.addProperty("id", s.id);
            j.addProperty("name", s.name);
            j.addProperty("max", s.max);
            j.addProperty("keep", s.keep);
            if (!s.owner.isEmpty()) j.addProperty("source", s.owner);
            list.add(j);
        }
        return list;
    }

    private NamespacedKey key(String id) { return new NamespacedKey(plugin, "slot_" + id); }

    public ItemStack get(Player p, String id) {
        byte[] data = p.getPersistentDataContainer().get(key(id), PersistentDataType.BYTE_ARRAY);
        try {
            return data == null ? ItemStack.empty() : ItemStack.deserializeBytes(data);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("No se pudo leer la ranura '" + id + "' de " + p.getName() + ": " + e.getMessage());
            return ItemStack.empty();
        }
    }

    public void set(Player p, String id, ItemStack item) {
        if (item == null || item.isEmpty()) p.getPersistentDataContainer().remove(key(id));
        else p.getPersistentDataContainer().set(key(id), PersistentDataType.BYTE_ARRAY, item.serializeAsBytes());
        send(core.viewer(p), id);
    }

    private void send(Viewer v, String id) {
        if (v.protocol < 2) return;
        JsonObject o = new JsonObject();
        o.add(id, json(get(v.player, id)));
        core.sync().send(v.player, "slots", o);
    }

    void sendAll(Viewer v) {
        if (v.protocol < 2) return;
        JsonObject o = new JsonObject();
        for (String id : all().keySet()) o.add(id, json(get(v.player, id)));
        if (!o.isEmpty()) core.sync().send(v.player, "slots", o);
    }

    public static JsonElement json(ItemStack item) {
        return item == null || item.isEmpty() ? JsonNull.INSTANCE : Bukkit.getUnsafe().serializeItemAsJson(item);
    }

    /** screen: la gui es una pantalla sin cursor de items; ahí se cambia con lo que lleva en la mano. */
    void click(Player p, String id, int button, boolean shift, boolean screen) {
        Slot s = slot(id);
        if (s == null || p.isDead() || p.getGameMode() == GameMode.SPECTATOR) return;
        if (p.getGameMode() == GameMode.CREATIVE && !screen) {
            p.sendActionBar(Component.text("En creativo no se pueden usar estas ranuras", NamedTextColor.RED));
            return;
        }
        ItemStack in = get(p, id), held = screen ? p.getInventory().getItemInMainHand().clone() : p.getItemOnCursor().clone();
        ItemStack newIn, newHeld;
        if (shift) {
            if (in.isEmpty()) return;
            newIn = null;
            newHeld = held;
        } else if (held.isEmpty()) {
            if (in.isEmpty()) return;
            int take = button == 1 ? (in.getAmount() + 1) / 2 : in.getAmount();
            newHeld = in.asQuantity(take);
            newIn = in.getAmount() == take ? ItemStack.empty() : in.asQuantity(in.getAmount() - take);
        } else {
            if (!s.accepts.test(held)) {
                p.sendActionBar(Component.text("Ese item no va en esta ranura", NamedTextColor.RED));
                return;
            }
            int max = Math.min(s.max, held.getMaxStackSize());
            if (in.isEmpty() || in.isSimilar(held)) {
                int has = in.isEmpty() ? 0 : in.getAmount(), put = Math.min(button == 1 ? 1 : held.getAmount(), max - has);
                if (put <= 0) return;
                newIn = held.asQuantity(has + put);
                newHeld = held.getAmount() == put ? ItemStack.empty() : held.asQuantity(held.getAmount() - put);
            } else {
                if (held.getAmount() > max) return;
                newIn = held;
                newHeld = in;
            }
        }
        if (!new GuiSlotChangeEvent(p, id, in, newIn == null ? ItemStack.empty() : newIn).callEvent()) return;
        if (newIn == null) {
            // Con shift va al inventario; lo que no quepa se queda en la ranura
            Map<Integer, ItemStack> left = p.getInventory().addItem(in.clone());
            set(p, id, left.isEmpty() ? null : left.values().iterator().next());
            return;
        }
        set(p, id, newIn);
        if (screen) p.getInventory().setItemInMainHand(newHeld);
        else p.setItemOnCursor(newHeld);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory()) return;
        for (Slot s : all().values()) {
            if (s.keep) continue;
            ItemStack item = get(event.getPlayer(), s.id);
            if (item.isEmpty()) continue;
            event.getDrops().add(item);
            set(event.getPlayer(), s.id, null);
        }
    }
}
