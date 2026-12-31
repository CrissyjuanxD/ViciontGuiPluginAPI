package com.crissyjuanxd.viciontguiplugin.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Un jugador pulsó una de las teclas configuradas. guiId o action pueden ser null. */
public class GuiKeyEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String keyId;
    private final String guiId;
    private final String action;
    private boolean cancelled;

    public GuiKeyEvent(Player player, String keyId, String guiId, String action) {
        this.player = player;
        this.keyId = keyId;
        this.guiId = guiId;
        this.action = action;
    }

    public Player getPlayer() { return player; }

    public String getKeyId() { return keyId; }

    public String getGuiId() { return guiId; }

    public String getAction() { return action; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
