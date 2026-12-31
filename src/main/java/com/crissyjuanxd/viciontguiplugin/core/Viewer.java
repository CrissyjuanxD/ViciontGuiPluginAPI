package com.crissyjuanxd.viciontguiplugin.core;

import com.crissyjuanxd.viciontguiplugin.api.GuiText;
import com.google.gson.JsonObject;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Lo que el plugin sabe de un jugador conectado. */
public final class Viewer {
    /**
     * raw: la gui como la armó el plugin, sin los cambios de la interfaz.
     * run cambia cuando tiene que volver a salir desde el principio, y timer cuando solo vuelve a contar su tiempo.
     * seconds: lo que dura puesta, 0 si no se quita sola; until: cuándo se acaba.
     */
    public record Shown(String id, String raw, String sent, int run, int timer, double seconds, long until) {
        Shown(String id, String raw, String sent) { this(id, raw, sent, 0, 0, 0, 0); }

        boolean over() { return until > 0 && System.currentTimeMillis() >= until; }
    }

    public final Player player;
    /** 0: todavía no se sabe o no tiene el mod; 1: mod viejo; 2: esta versión. */
    public volatile int protocol;
    volatile boolean editor;
    final Map<String, Shown> overlays = new ConcurrentHashMap<>();
    volatile Shown screen;
    /** Los textos que tiene puestos, por su id. */
    final Map<String, GuiText> texts = new ConcurrentHashMap<>();
    /** Las que salen siempre pero duran un tiempo y ya se fueron: no vuelven a salir solas. */
    final Set<String> done = ConcurrentHashMap.newKeySet();
    int runs;
    /** Cuántas veces la hizo salir cada disparador, para que mande el último. */
    final Map<String, Integer> turns = new HashMap<>();
    /** Lo último que se le mandó de cada variable. */
    final Map<String, String> sentVars = new HashMap<>();
    /** Las que puso un plugin a mano con setVar. */
    final Map<String, String> pushed = new ConcurrentHashMap<>();
    /** Las guis que está editando, como las mandó su plugin al abrirlas. */
    final Map<String, JsonObject> editing = new ConcurrentHashMap<>();
    /** Los inventarios custom cuyo diseño ya tiene, con la versión que se le mandó. */
    final Map<String, String> layouts = new ConcurrentHashMap<>();
    public final Map<String, StringBuilder> parts = new HashMap<>();
    final Map<String, Long> cooldowns = new HashMap<>();
    boolean joined;
    private long window;
    private int messages;

    Viewer(Player player) { this.player = player; }

    /** Tope de mensajes por segundo, para que un cliente roto o trampeado no cargue al server. */
    public boolean tooFast(int max) {
        long now = System.currentTimeMillis();
        if (now - window > 1000) {
            window = now;
            messages = 0;
        }
        return ++messages > max;
    }
}
