package com.crissyjuanxd.viciontguiplugin.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

/** Cambió lo que hay en una ranura custom del jugador. Si se cancela, el item se queda como estaba. */
public class GuiSlotChangeEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String slotId;
    private final ItemStack oldItem;
    private final ItemStack newItem;
    private boolean cancelled;

    public GuiSlotChangeEvent(Player player, String slotId, ItemStack oldItem, ItemStack newItem) {
        this.player = player;
        this.slotId = slotId;
        this.oldItem = oldItem;
        this.newItem = newItem;
    }

    public Player getPlayer() { return player; }

    public String getSlotId() { return slotId; }

    public ItemStack getOldItem() { return oldItem; }

    public ItemStack getNewItem() { return newItem; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
