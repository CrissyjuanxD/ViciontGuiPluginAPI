package com.crissyjuanxd.viciontguiplugin.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Cambió una opción que un plugin registró con ViciontGuiAPI.options. player es null si la cambió otro plugin. */
public class GuiOptionChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String pluginName;
    private final String key;
    private final String value;

    public GuiOptionChangeEvent(Player player, String pluginName, String key, String value) {
        this.player = player;
        this.pluginName = pluginName;
        this.key = key;
        this.value = value;
    }

    public Player getPlayer() { return player; }

    public String getPluginName() { return pluginName; }

    public String getKey() { return key; }

    public String getValue() { return value; }

    @Override
    public HandlerList getHandlers() { return HANDLERS; }

    public static HandlerList getHandlerList() { return HANDLERS; }
}
