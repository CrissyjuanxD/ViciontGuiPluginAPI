package com.crissyjuanxd.viciontguiplugin.api;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Presenta una gui de un plugin a la interfaz del mod, para que salga con su nombre, se pueda abrir desde una tecla o
 * un botón y se pueda editar sin que nadie la haya abierto antes. Se usa con ViciontGuiAPI.register(plugin, "id").
 */
public final class GuiRegistration {
    public final String id;
    public final Plugin plugin;
    private String name, about = "";
    private Consumer<Player> opener;
    private Function<Player, GuiBuilder> sample;

    GuiRegistration(Plugin plugin, String id) {
        this.plugin = plugin;
        this.id = id;
        name = id;
    }

    public GuiRegistration name(String name) { this.name = name; return this; }

    /** Una línea que explica para qué es. */
    public GuiRegistration about(String about) { this.about = about; return this; }

    /** Cómo se abre. Con esto se le puede poner una tecla o abrirla desde un botón de otra gui. */
    public GuiRegistration opener(Consumer<Player> opener) { this.opener = opener; return this; }

    /** Un ejemplo con datos inventados para el editor, si la gui no siempre está a mano (un HUD de evento, por ejemplo). */
    public GuiRegistration sample(Function<Player, GuiBuilder> sample) { this.sample = sample; return this; }

    public String name() { return name; }

    public String about() { return about; }

    public Consumer<Player> opener() { return opener; }

    public Function<Player, GuiBuilder> sample() { return sample; }
}
