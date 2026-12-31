package com.crissyjuanxd.viciontguiplugin.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Alguien creó, cambió o borró una gui desde la interfaz del mod. Los cambios ya están aplicados. */
public class GuiEditEvent extends Event {
    public enum Change { CREATED, CHANGED, RESET, DELETED }

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String guiId;
    private final Change change;

    public GuiEditEvent(Player player, String guiId, Change change) {
        this.player = player;
        this.guiId = guiId;
        this.change = change;
    }

    public Player getPlayer() { return player; }

    public String getGuiId() { return guiId; }

    public Change getChange() { return change; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
