package com.crissyjuanxd.viciontguiplugin.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** El jugador dejó de ver una pantalla. */
public class GuiCloseEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String guiId;

    public GuiCloseEvent(Player player, String guiId) {
        this.player = player;
        this.guiId = guiId;
    }

    public Player getPlayer() { return player; }

    public String getGuiId() { return guiId; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
