package com.crissyjuanxd.viciontguiplugin.network;

import com.crissyjuanxd.viciontguiplugin.core.GuiCore;
import com.crissyjuanxd.viciontguiplugin.core.J;
import com.crissyjuanxd.viciontguiplugin.core.Viewer;
import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Canal de ida y vuelta con el mod (el mismo formato que SyncPayload). Lo que no cabe en un mensaje viaja en partes. */
public final class SyncChannel implements PluginMessageListener {
    public static final String CHANNEL = "viciontguis:sync";
    private static final int PART = 7000, MAX_PARTS_EDITOR = 400, MAX_PARTS_PLAYER = 3, MAX_PER_SECOND = 40, MAX_PER_SECOND_EDITOR = 900;

    private final Plugin plugin;
    private final GuiCore core;

    public SyncChannel(Plugin plugin, GuiCore core) {
        this.plugin = plugin;
        this.core = core;
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
    }

    public void send(Player player, String type, JsonObject body) {
        List<String> parts = split(body.toString());
        for (int i = 0; i < parts.size(); i++) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ByteBufUtil.writeString(out, type);
            ByteBufUtil.writeVarInt(out, i);
            ByteBufUtil.writeVarInt(out, parts.size());
            ByteBufUtil.writeString(out, parts.get(i));
            player.sendPluginMessage(plugin, CHANNEL, out.toByteArray());
        }
    }

    // Sin partir por la mitad un emoji ni otro carácter de dos piezas
    private static List<String> split(String s) {
        List<String> parts = new ArrayList<>();
        int at = 0;
        do {
            int end = Math.min(s.length(), at + PART);
            if (end < s.length() && Character.isHighSurrogate(s.charAt(end - 1))) end--;
            parts.add(s.substring(at, end));
            at = end;
        } while (at < s.length());
        return parts;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel)) return;
        Viewer v = core.viewer(player);
        boolean editor = core.canEdit(player);
        if (v.tooFast(editor ? MAX_PER_SECOND_EDITOR : MAX_PER_SECOND)) return;
        String type, body;
        try {
            int[] at = {0};
            type = ByteBufUtil.readString(message, at);
            int part = ByteBufUtil.readVarInt(message, at), parts = ByteBufUtil.readVarInt(message, at);
            body = ByteBufUtil.readString(message, at);
            if (parts < 1 || parts > (editor ? MAX_PARTS_EDITOR : MAX_PARTS_PLAYER) || part < 0 || part >= parts) return;
            if (parts > 1) {
                StringBuilder all = part == 0 ? new StringBuilder() : v.parts.get(type);
                if (all == null) return;
                all.append(body);
                v.parts.put(type, all);
                if (part + 1 < parts) return;
                v.parts.remove(type);
                body = all.toString();
            }
        } catch (RuntimeException e) {
            return;
        }
        JsonObject o = J.parse(body);
        if (o == null) return;
        try {
            core.receive(v, type, o);
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Error con el mensaje '" + type + "' de " + player.getName(), e);
        }
    }
}
