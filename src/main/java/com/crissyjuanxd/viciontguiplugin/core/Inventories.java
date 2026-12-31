package com.crissyjuanxd.viciontguiplugin.core;

import com.google.gson.JsonObject;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Inventarios de verdad con diseño propio. El título lleva escondido qué diseño usar: el mod lo reconoce, y quien no
 * tenga el mod ve un cofre normal con su nombre.
 */
public final class Inventories implements Listener {
    private static final String TITLE = "viciontguis.gui.";

    /** Un inventario creado en la interfaz. owner es null si lo comparten todos. */
    private static final class Box implements InventoryHolder {
        final String id;
        final UUID owner;
        final boolean save;
        Inventory inventory;
        /** Lo que había de más si alguien achicó el inventario: no se pierde. */
        ItemStack[] extra = new ItemStack[0];

        Box(String id, UUID owner, boolean save) {
            this.id = id;
            this.owner = owner;
            this.save = save;
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    private record Opening(String id, Component title) {}

    private record Shown(Inventory inventory, BitSet seen) {}

    private final Plugin plugin;
    private final GuiCore core;
    private final Map<UUID, Opening> opening = new HashMap<>();
    private final Map<String, Box> shared = new HashMap<>();
    /** Quién tiene abierto un inventario con slots que su diseño no enseña. */
    private final Map<UUID, Shown> shown = new HashMap<>();

    Inventories(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
    }

    /** raw: el diseño ya listo para mandar. */
    void open(Player p, String id, String raw, Inventory inventory, Component title) {
        Viewer v = core.viewer(p);
        if (v.protocol >= 2) layout(v, id, raw);
        boolean box = inventory.getHolder(false) instanceof Box;
        opening.put(p.getUniqueId(), v.protocol >= 2 ? new Opening(id, title) : new Opening(null, title));
        try {
            p.openInventory(inventory);
        } finally {
            opening.remove(p.getUniqueId());
        }
        BitSet seen = v.protocol >= 2 || box ? seen(J.parse(raw)) : null;
        if (seen != null && seen.cardinality() < inventory.getSize()) shown.put(p.getUniqueId(), new Shown(inventory, seen));
    }

    /** Los slots del inventario que enseña un diseño. */
    private static BitSet seen(JsonObject gui) {
        BitSet seen = new BitSet();
        for (JsonObject e : J.objects(J.arr(gui, "elements"))) {
            if (!J.str(e, "type", "").equals("slots") || !J.str(e, "inventory", "container").equals("container")) continue;
            int from = Math.clamp(J.integer(e, "first_slot", 0), 0, 54);
            seen.set(from, Math.clamp((long) from + (long) Math.max(1, J.integer(e, "columns", 1)) * Math.max(1, J.integer(e, "rows", 1)), from, 54));
        }
        return seen;
    }

    /** Con shift un item puede caer en un slot que el diseño no enseña, y ahí no se vería: solo se usan los que se ven. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onShift(InventoryClickEvent event) {
        if (event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY) return;
        Shown s = shown.get(event.getWhoClicked().getUniqueId());
        Inventory top = event.getView().getTopInventory();
        if (s == null || !s.inventory.equals(top) || event.getClickedInventory() == null || event.getClickedInventory().equals(top)) return;
        event.setCancelled(true);
        ItemStack moving = event.getCurrentItem();
        if (moving == null || moving.isEmpty()) return;
        moving = moving.clone();
        int max = Math.min(moving.getMaxStackSize(), top.getMaxStackSize()), size = top.getSize();
        for (int pass = 0; pass < 2; pass++)
            for (int i = s.seen.nextSetBit(0); i >= 0 && i < size && !moving.isEmpty(); i = s.seen.nextSetBit(i + 1)) {
                ItemStack in = top.getItem(i);
                boolean empty = in == null || in.isEmpty();
                if (pass == 0 ? empty || !in.isSimilar(moving) : !empty) continue;
                int now = empty ? 0 : in.getAmount(), put = Math.min(max - now, moving.getAmount());
                if (put <= 0) continue;
                top.setItem(i, moving.asQuantity(now + put));
                moving.setAmount(moving.getAmount() - put);
            }
        event.setCurrentItem(moving.isEmpty() ? null : moving);
    }

    /** Manda un diseño si el jugador no lo tiene ya. raw null: lo olvida. */
    void layout(Viewer v, String id, String raw) {
        if (raw == null ? v.layouts.remove(id) == null : raw.equals(v.layouts.put(id, raw))) return;
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        if (raw != null) o.add("gui", J.parse(raw));
        core.sync().send(v.player, "inventory", o);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        Opening o = opening.get(event.getPlayer().getUniqueId());
        if (o == null) return;
        String fallback = LegacyComponentSerializer.legacySection().serialize(o.title);
        event.titleOverride(o.id == null ? o.title : Component.translatable(TITLE + o.id, fallback));
    }

    /** Abre un inventario creado en la interfaz. */
    void open(Player p, GuiDef def, String raw) {
        String save = J.str(def.inventory, "save", "player");
        // Tiene los slots que enseña su diseño; el juego los cuenta de nueve en nueve
        int size = Math.clamp((seen(J.parse(raw)).length() + 8) / 9, 1, 6) * 9;
        Component title = LegacyComponentSerializer.legacyAmpersand().deserialize(J.str(def.inventory, "title", def.name));
        Box box;
        if (save.equals("shared")) {
            box = shared.get(def.id);
            if (box == null || box.inventory.getSize() != size) {
                if (box != null) close(box);
                box = load(new Box(def.id, null, true), size, title);
                shared.put(def.id, box);
            }
        } else box = load(new Box(def.id, p.getUniqueId(), save.equals("player")), size, title);
        open(p, def.id, raw, box.inventory, title);
    }

    private static String file(Box b) {
        return "inventarios/" + b.id + "/" + (b.owner == null ? "compartido" : b.owner) + ".dat";
    }

    private Box load(Box b, int size, Component title) {
        b.inventory = Bukkit.createInventory(b, size, title);
        if (!b.save) return b;
        ItemStack[] items = pending.get(file(b));
        if (items == null) {
            byte[] data = core.store.readBytes(file(b));
            if (data == null) return b;
            items = ItemStack.deserializeItemsFromBytes(data);
        }
        b.inventory.setContents(Arrays.copyOf(items, Math.min(items.length, size)));
        if (items.length > size) b.extra = Arrays.copyOfRange(items, size, items.length);
        return b;
    }

    /** Lo último guardado, por si se vuelve a abrir antes de que termine de escribirse. */
    private final Map<String, ItemStack[]> pending = new HashMap<>();

    private void save(Box b) {
        if (!b.save) return;
        ItemStack[] now = b.inventory.getContents(), all = Arrays.copyOf(now, now.length + b.extra.length);
        for (int i = 0; i < now.length; i++) all[i] = now[i] == null ? null : now[i].clone();
        System.arraycopy(b.extra, 0, all, now.length, b.extra.length);
        pending.put(file(b), all);
        core.store.writeBytes(file(b), ItemStack.serializeItemsAsBytes(all));
    }

    private void close(Box b) {
        for (var viewer : java.util.List.copyOf(b.inventory.getViewers())) viewer.closeInventory();
        save(b);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        shown.remove(event.getPlayer().getUniqueId());
        if (!(event.getInventory().getHolder(false) instanceof Box b)) return;
        if (b.save) save(b);
        else for (ItemStack i : b.inventory.getContents()) {
            // Los que no guardan devuelven lo que se haya dejado dentro
            if (i == null || i.isEmpty()) continue;
            event.getPlayer().getInventory().addItem(i).values().forEach(left -> event.getPlayer().getWorld().dropItemNaturally(event.getPlayer().getLocation(), left));
        }
        if (!b.save) b.inventory.clear();
    }

    /** El inventario cambió de tamaño, de tipo o se borró: el compartido se guarda y se suelta. */
    void changed(String id) {
        Box b = shared.remove(id);
        if (b != null) close(b);
    }

    void closeAll() {
        for (Player p : Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Box) p.closeInventory();
    }
}
