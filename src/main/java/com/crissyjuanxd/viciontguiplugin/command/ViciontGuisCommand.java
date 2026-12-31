package com.crissyjuanxd.viciontguiplugin.command;

import com.crissyjuanxd.viciontguiplugin.api.ViciontGuiAPI;
import com.crissyjuanxd.viciontguiplugin.core.GuiCore;
import com.crissyjuanxd.viciontguiplugin.core.Variables;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** /viciontguis abre la interfaz; con más palabras hace lo mismo que se puede hacer desde ella. */
public final class ViciontGuisCommand implements TabExecutor {
    private static final List<String> SUBS = List.of("abrir", "cerrar", "evento", "var", "item", "texto", "editartexto", "quitartexto", "recargar");
    private static final List<String> ANIMS = List.of("default", "none", "fade", "izquierda", "derecha", "arriba", "abajo", "zoom", "pop", "drop", "spin", "unfold", "shake", "zoom+fade");
    private static final List<String> PLACES = List.of("topleft", "topcenter", "topright", "left", "center", "right", "bottomleft", "bottomcenter", "bottomright", "50,20", "50,75");

    private final GuiCore core;

    public ViciontGuisCommand(GuiCore core) { this.core = core; }

    private static void say(CommandSender to, boolean ok, String text) {
        to.sendMessage(Component.text(text, ok ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.RED));
    }

    private static List<Player> targets(CommandSender sender, String[] args, int at) {
        if (args.length <= at) return sender instanceof Player p ? List.of(p) : List.of();
        List<Player> list = new ArrayList<>();
        try {
            for (Entity e : Bukkit.selectEntities(sender, args[at])) if (e instanceof Player p) list.add(p);
        } catch (IllegalArgumentException e) {
            return List.of();
        }
        return list;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) say(sender, false, "La interfaz solo la abre un jugador.");
            else if (core.protocol(p) < 2) say(p, false, core.protocol(p) == 0 ? "Necesitas el mod ViciontGuis para abrir la interfaz." : "Tu mod ViciontGuis es viejo: hace falta la versión 2.");
            else core.openEditor(p);
            return true;
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("recargar")) {
            core.reload();
            say(sender, true, "Guis, teclas, variables, ranuras y opciones vueltas a leer.");
            return true;
        }
        if (args.length < 2 || !SUBS.contains(sub)) {
            help(sender);
            return true;
        }
        int who = switch (sub) { case "var" -> 4; case "item" -> 3; default -> 2; };
        if (sub.equals("var")) return var(sender, args);
        if (sub.equals("texto") || sub.equals("editartexto")) return text(sender, args, sub.startsWith("editar"));
        if (sub.equals("quitartexto")) return removeText(sender, args);
        List<Player> players = targets(sender, args, who);
        if (players.isEmpty()) {
            say(sender, false, "No hay ningún jugador así.");
            return true;
        }
        switch (sub) {
            case "abrir" -> {
                int n = 0;
                for (Player p : players) if (core.open(p, args[1], null)) n++;
                say(sender, n > 0, n > 0 ? "\"" + args[1] + "\" abierta a " + n + (n == 1 ? " jugador." : " jugadores.") : "No existe esa gui, o solo la abre su plugin.");
            }
            case "cerrar" -> {
                for (Player p : players) core.hideAny(p, args[1]);
                say(sender, true, "\"" + args[1] + "\" cerrada.");
            }
            case "evento" -> {
                int n = 0;
                for (Player p : players) n += core.triggers.event(p, args[1], null);
                say(sender, n > 0, n > 0 ? "Evento avisado: salieron " + n + " guis." : "Ninguna gui sale con ese evento.");
            }
            case "item" -> item(sender, args, players);
            default -> help(sender);
        }
        return true;
    }

    // /viciontguis item <id> [cantidad] [jugador]
    private void item(CommandSender sender, String[] args, List<Player> players) {
        ItemStack item = core.myItems.get(args[1]);
        if (item == null) {
            say(sender, false, "No existe ese item. Se crean en la interfaz, en Items.");
            return;
        }
        int amount;
        try {
            amount = args.length > 2 ? Math.clamp(Integer.parseInt(args[2]), 1, 6400) : 1;
        } catch (NumberFormatException e) {
            say(sender, false, "La cantidad va antes del jugador: /viciontguis item " + args[1] + " <cantidad> [jugador]");
            return;
        }
        for (Player p : players) {
            for (int left = amount; left > 0; left -= item.getMaxStackSize())
                p.getInventory().addItem(item.asQuantity(Math.min(left, item.getMaxStackSize()))).values().forEach(i -> p.getWorld().dropItemNaturally(p.getLocation(), i));
        }
        say(sender, true, amount + " de \"" + args[1] + "\" para " + (players.size() == 1 ? players.getFirst().getName() : players.size() + " jugadores") + ".");
    }

    // /viciontguis var <nombre> <ver|poner|sumar> <valor> [jugador]
    private boolean var(CommandSender sender, String[] args) {
        Variables.Def d = core.variables.def(args[1]);
        boolean see = args.length > 2 && args[2].equalsIgnoreCase("ver"), known = d != null || core.variables.known().contains(args[1]);
        if (!known || args.length < 3 || d == null && !see) {
            say(sender, false, !known ? "No existe esa variable. Se crean en la interfaz, en Variables."
                    : args.length < 3 ? "/viciontguis var " + args[1] + " <ver|poner|sumar> <valor> [jugador]" : "Esa la maneja un plugin: solo se puede ver.");
            return true;
        }
        if (!see && args.length < 4) {
            say(sender, false, "Falta el valor.");
            return true;
        }
        List<Player> players = targets(sender, args, see ? 3 : 4);
        if (d != null ? d.global() : core.variables.get(null, args[1]) != null) players = java.util.Collections.singletonList(null);
        if (players.isEmpty()) {
            say(sender, false, "No hay ningún jugador así.");
            return true;
        }
        for (Player p : players) {
            if (!see) core.variables.change(p, args[1], args[2].equalsIgnoreCase("sumar") ? "add" : "set", args[3]);
            if (players.size() <= 5) say(sender, true, args[1] + (p == null ? "" : " de " + p.getName()) + ": " + core.variables.get(p, args[1]));
        }
        return true;
    }

    // /viciontguis texto <jugador> <id> <tamaño> <animación> <fondo> <segundos> <sitio> <texto...>
    // /viciontguis editartexto: igual, y "-" deja eso como está
    private boolean text(CommandSender sender, String[] args, boolean edit) {
        if (args.length < 9) {
            say(sender, false, "/viciontguis " + args[0] + " <jugador> <id> <tamaño> <animación> <fondo> <segundos> <sitio> <texto>" + (edit ? "  (\"-\" para dejar algo como está)" : ""));
            return true;
        }
        List<Player> players = targets(sender, args, 1);
        if (players.isEmpty()) {
            say(sender, false, "No hay ningún jugador así.");
            return true;
        }
        int size;
        long seconds;
        try {
            size = edit && args[3].equals("-") ? ViciontGuiAPI.KEEP_INT : Integer.parseInt(args[3]);
            seconds = edit && args[6].equals("-") ? ViciontGuiAPI.KEEP_DURATION : Math.max(0, Long.parseLong(args[6]));
        } catch (NumberFormatException e) {
            say(sender, false, "El tamaño y los segundos son números.");
            return true;
        }
        String text = String.join(" ", List.of(args).subList(8, args.length));
        for (Player p : players) {
            if (edit) ViciontGuiAPI.editText(p, args[2], size, args[4], args[5], seconds, args[7], text);
            else ViciontGuiAPI.sendText(p, args[2], size, args[4], args[5], (int) Math.min(seconds, 1_000_000), args[7], text);
        }
        say(sender, true, "Texto \"" + args[2] + "\" " + (edit ? "cambiado" : "enviado") + " a " + (players.size() == 1 ? players.getFirst().getName() : players.size() + " jugadores") + ".");
        return true;
    }

    // /viciontguis quitartexto <jugador> <id|texto|todos>
    private boolean removeText(CommandSender sender, String[] args) {
        List<Player> players = targets(sender, args, 1);
        if (args.length < 3 || players.isEmpty()) {
            say(sender, false, args.length < 3 ? "/viciontguis quitartexto <jugador> <id|texto|todos>" : "No hay ningún jugador así.");
            return true;
        }
        String what = String.join(" ", List.of(args).subList(2, args.length));
        for (Player p : players) {
            if (what.equalsIgnoreCase("todos")) ViciontGuiAPI.clearTexts(p);
            else ViciontGuiAPI.removeText(p, what);
        }
        say(sender, true, what.equalsIgnoreCase("todos") ? "Textos quitados." : "Texto \"" + what + "\" quitado.");
        return true;
    }

    private Stream<String> textTab(CommandSender sender, String[] args, boolean edit) {
        Stream<String> list = switch (args.length) {
            case 2 -> players();
            case 3 -> targets(sender, args, 1).stream().flatMap(p -> ViciontGuiAPI.getActiveTextIds(p).stream()).distinct();
            case 4 -> Stream.of("-4", "0", "4", "8", "12");
            case 5 -> ANIMS.stream();
            case 6 -> Stream.of("#000000", "#2b0047", "none", "fondo.png");
            case 7 -> Stream.of("0", "5", "10", "30");
            case 8 -> PLACES.stream();
            case 9 -> Stream.of("&d&lTítulo\\n&fOtra línea", "50%&+Brillo&-");
            default -> Stream.empty();
        };
        return edit && args.length > 3 && args.length < 10 ? Stream.concat(Stream.of("-"), list) : list;
    }

    private static Stream<String> players() { return Stream.concat(Stream.of("@a", "@s"), Bukkit.getOnlinePlayers().stream().map(Player::getName)); }

    private static void help(CommandSender to) {
        say(to, true, "/viciontguis - abre la interfaz");
        say(to, true, "/viciontguis abrir <gui> [jugador]");
        say(to, true, "/viciontguis cerrar <gui> [jugador]");
        say(to, true, "/viciontguis evento <nombre> [jugador]");
        say(to, true, "/viciontguis var <nombre> <ver|poner|sumar> <valor> [jugador]");
        say(to, true, "/viciontguis item <id> <cantidad> [jugador]");
        say(to, true, "/viciontguis texto <jugador> <id> <tamaño> <animación> <fondo> <segundos> <sitio> <texto>");
        say(to, true, "/viciontguis editartexto ... (igual, con \"-\" en lo que no cambia)");
        say(to, true, "/viciontguis quitartexto <jugador> <id|todos>");
        say(to, true, "/viciontguis recargar");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        Stream<String> out = Stream.empty();
        String sub = args[0].toLowerCase();
        if (args.length == 1) out = SUBS.stream();
        else if (sub.equals("texto") || sub.equals("editartexto")) out = textTab(sender, args, sub.startsWith("editar"));
        else if (sub.equals("quitartexto")) out = args.length == 2 ? players() : args.length > 3 ? out : Stream.concat(Stream.of("todos"), textTab(sender, args, false));
        else if (args.length == 2) out = switch (sub) {
            case "abrir", "cerrar" -> core.openable().stream();
            case "evento" -> core.triggers.events().stream();
            case "var" -> core.variables.known().stream();
            case "item" -> core.myItems.ids().stream();
            default -> out;
        };
        else if (sub.equals("var") && args.length == 3) out = Stream.of("ver", "poner", "sumar");
        else if (sub.equals("item") && args.length == 3) out = Stream.of("1", "16", "64");
        else if (args.length == (sub.equals("var") ? args[2].equalsIgnoreCase("ver") ? 4 : 5 : sub.equals("item") ? 4 : 3)) out = players();
        String start = args[args.length - 1].toLowerCase();
        return out.filter(s -> s.toLowerCase().startsWith(start)).sorted().toList();
    }
}
