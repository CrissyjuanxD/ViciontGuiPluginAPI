package com.crissyjuanxd.viciontguiplugin.api;

/** Hacia dónde se llena una barra. */
public enum ProgressDirection {
    LEFT_TO_RIGHT, RIGHT_TO_LEFT, BOTTOM_TO_TOP, TOP_TO_BOTTOM, CENTER_HORIZONTAL, CENTER_VERTICAL;

    public String jsonName() { return name().toLowerCase(); }
}
