package com.crissyjuanxd.viciontguiplugin.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Cambió una variable creada en la interfaz del mod. player es null si la variable es de todo el server. */
public class GuiVariableChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String name;
    private final String oldValue;
    private final String newValue;

    public GuiVariableChangeEvent(Player player, String name, String oldValue, String newValue) {
        this.player = player;
        this.name = name;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    public Player getPlayer() { return player; }

    public String getName() { return name; }

    public String getOldValue() { return oldValue; }

    public String getNewValue() { return newValue; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
