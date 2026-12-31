package com.crissyjuanxd.viciontguiplugin.api;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Una barra que se llena o se vacía, como la bossbar del juego pero con diseño propio: vida de un jefe, combustible,
 * poderes... Se le pueden poner textos y cualquier otro objeto encima con element.
 */
public final class ViciontBossBar {
    public static final String BAR_ELEMENT_ID = "bar";
    private static final Map<String, ViciontBossBar> REGISTRY = new ConcurrentHashMap<>();

    private final String id;
    private final GuiElementBuilder bar;
    private final List<GuiElementBuilder> extra = new ArrayList<>();
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    private Consumer<GuiBuilder> design = g -> {};
    private GuiTarget target = GuiTarget.HUD;
    private boolean fixedScale, visible = true;
    private float progress = 1f;

    private ViciontBossBar(String id, String background, String fill, int width, int height) {
        this.id = id;
        bar = GuiElementBuilder.progressBar(BAR_ELEMENT_ID, background, fill, progress).size(width, height).anchor("top_center").position(0, height / 2 + 12).progressSpeed(6f);
    }

    /** Las texturas van con su ruta entera; con null, la barra es de color y se diseña con barElement(). */
    public static ViciontBossBar create(String id, String backgroundTexture, String progressTexture, int width, int height) {
        ViciontBossBar before = REGISTRY.remove(id);
        if (before != null) before.removeAll();
        ViciontBossBar b = new ViciontBossBar(id, backgroundTexture, progressTexture, width, height);
        REGISTRY.put(id, b);
        return b;
    }

    public static ViciontBossBar get(String id) { return REGISTRY.get(id); }

    public static void removeFromAll(Player player) {
        for (ViciontBossBar b : REGISTRY.values()) b.viewers.remove(player.getUniqueId());
    }

    public ViciontBossBar anchor(String anchor) { bar.anchor(anchor); return this; }

    public ViciontBossBar position(int x, int y) { bar.position(x, y); return this; }

    public ViciontBossBar textureSize(int texWidth, int texHeight) { bar.textureSize(texWidth, texHeight); return this; }

    /** La parte de la textura que es la barra; el resto se ve siempre. */
    public ViciontBossBar fillArea(int x, int y, int width, int height) { bar.fillArea(x, y, width, height); return this; }

    public ViciontBossBar direction(ProgressDirection direction) { bar.direction(direction); return this; }

    public ViciontBossBar progressSpeed(float speed) { bar.progressSpeed(speed); return this; }

    public ViciontBossBar animSpeed(float speed) { bar.animSpeed(speed); return this; }

    public ViciontBossBar target(GuiTarget target) {
        this.target = target == null || target == GuiTarget.SCREEN ? GuiTarget.HUD : target;
        return this;
    }

    public ViciontBossBar fixedScale(boolean fixedScale) { this.fixedScale = fixedScale; return this; }

    /** Un objeto más encima de la barra: un texto, un icono... */
    public ViciontBossBar element(GuiElementBuilder element) { extra.add(element); return this; }

    public ViciontBossBar clearElements() { extra.clear(); return this; }

    /** Ajustes de la gui entera: cómo aparece, qué partes del HUD oculta... */
    public ViciontBossBar design(Consumer<GuiBuilder> design) { this.design = this.design.andThen(design); return this; }

    /** La barra en sí, para cambiarle colores, rastro, animaciones o lo que haga falta. */
    public GuiElementBuilder barElement() { return bar; }

    public float getProgress() { return progress; }

    public void setProgress(float progress) {
        float next = Float.isNaN(progress) ? 0f : Math.clamp(progress, 0f, 1f);
        if (next == this.progress) return;
        this.progress = next;
        bar.progress(next);
        update();
    }

    public void setProgress(double current, double max) { setProgress(max <= 0 ? 0f : (float) (current / max)); }

    public void addProgress(float delta) { setProgress(progress + delta); }

    public boolean isVisible() { return visible; }

    public void setVisible(boolean visible) {
        if (this.visible == visible) return;
        this.visible = visible;
        if (visible) update();
        else for (Player p : online()) ViciontGuiAPI.removeOverlay(p, id);
    }

    public void addPlayer(Player player) {
        viewers.add(player.getUniqueId());
        if (visible) ViciontGuiAPI.setOverlay(player, gui());
    }

    public void removePlayer(Player player) {
        if (viewers.remove(player.getUniqueId())) ViciontGuiAPI.removeOverlay(player, id);
    }

    public void removeAll() {
        for (Player p : online()) ViciontGuiAPI.removeOverlay(p, id);
        viewers.clear();
    }

    public List<Player> getPlayers() { return List.copyOf(online()); }

    public boolean hasPlayer(Player player) { return viewers.contains(player.getUniqueId()); }

    public void destroy() {
        removeAll();
        REGISTRY.remove(id, this);
    }

    public String getId() { return id; }

    /** Vuelve a mandarla, después de cambiar algo que no sea lo llena que está. */
    public void update() {
        if (visible) for (Player p : online()) ViciontGuiAPI.setOverlay(p, gui());
    }

    private GuiBuilder gui() {
        GuiBuilder gui = GuiBuilder.create(id).target(target).fixedScale(fixedScale).element(bar);
        extra.forEach(gui::element);
        design.accept(gui);
        return gui;
    }

    private List<Player> online() {
        List<Player> list = new ArrayList<>();
        for (UUID u : viewers) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) list.add(p);
        }
        return list;
    }
}
