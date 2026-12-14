package com.squacks.crates.cmd;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.KeyDef;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Comando /sq con autocompletado y permisos independientes (configurables en permissions.yml). */
public class SqCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = Arrays.asList("help", "menu", "reload", "save", "create", "delete", "edit",
            "setcrate", "preview", "stars", "rewards", "hologram", "start", "give", "keys", "claim", "keyall");

    private final SquackSCrates plugin;

    public SqCommand(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    private boolean allowed(CommandSender s, String sub) {
        String perm = plugin.cfg().get("permissions").getString("commands." + sub, "squackscrates.admin");
        return perm == null || perm.isEmpty() || s.hasPermission(perm);
    }

    private Player playerOnly(CommandSender s) {
        if (s instanceof Player) {
            return (Player) s;
        }
        Msg.send(s, "only-players");
        return null;
    }

    private Crate crateArg(CommandSender s, String id) {
        Crate c = plugin.crates().get(id);
        if (c == null) {
            Msg.send(s, "unknown-crate", "%crate%", id);
        }
        return c;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        try {
            return handle(s, a);
        } catch (Exception ex) {
            plugin.getLogger().warning("Error en /sq " + String.join(" ", a) + ": " + ex);
            ex.printStackTrace();
            Msg.plain(s, "&cOcurrió un error interno. Revisa la consola.");
            return true;
        }
    }

    private boolean handle(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        if (!SUBS.contains(sub)) {
            sub = "help";
        }
        if (!allowed(s, sub)) {
            Msg.send(s, "no-permission");
            return true;
        }
        switch (sub) {
            case "help":
                help(s);
                return true;
            case "menu": {
                Player p = playerOnly(s);
                if (p != null) {
                    plugin.gui().openMain(p);
                }
                return true;
            }
            case "reload":
                plugin.reloadAll();
                Msg.send(s, "reloaded");
                return true;
            case "save":
                plugin.cfg().backup();
                plugin.cfg().saveAll();
                plugin.data().flush();
                Msg.send(s, "saved");
                return true;
            case "create": {
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq create <crate>");
                    return true;
                }
                String id = a[1].toLowerCase(Locale.ROOT);
                if (!Text.validId(id)) {
                    Msg.send(s, "invalid-id");
                    return true;
                }
                if (plugin.crates().get(id) != null) {
                    Msg.send(s, "crate-exists", "%crate%", id);
                    return true;
                }
                if (plugin.keys().get(id) == null) {
                    KeyDef k = plugin.keys().create(id);
                    k.lore = new ArrayList<>(Arrays.asList("&7Abre la crate %crate%", "", "&fHaz clic derecho sobre la crate", "&8SQUACKS STUDIO"));
                    plugin.keys().save(k);
                }
                Crate c = plugin.crates().create(id);
                Msg.send(s, "crate-created", "%crate%", id);
                if (s instanceof Player) {
                    plugin.gui().openCrateEdit((Player) s, c);
                }
                return true;
            }
            case "delete": {
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq delete <crate>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c == null) {
                    return true;
                }
                if (s instanceof Player) {
                    final Player p = (Player) s;
                    plugin.gui().openConfirm(p, "&c&lEliminar " + c.id, Arrays.asList(Text.color("&7Se eliminara la crate,"), Text.color("&7sus recompensas y su holograma.")), () -> {
                        plugin.crates().delete(c.id);
                        Msg.send(p, "crate-deleted", "%crate%", c.id);
                        p.closeInventory();
                    }, p::closeInventory);
                } else {
                    plugin.crates().delete(c.id);
                    Msg.send(s, "crate-deleted", "%crate%", c.id);
                }
                return true;
            }
            case "edit": {
                Player p = playerOnly(s);
                if (p == null) {
                    return true;
                }
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq edit <crate>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c != null) {
                    plugin.gui().openCrateEdit(p, c);
                }
                return true;
            }
            case "setcrate": {
                Player p = playerOnly(s);
                if (p == null) {
                    return true;
                }
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq setcrate <crate>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c == null) {
                    return true;
                }
                Block b = p.getTargetBlockExact(6);
                if (b == null || b.getType().isAir()) {
                    Msg.send(s, "crate-look-block");
                    return true;
                }
                plugin.crates().setLocation(c, b.getLocation());
                Msg.send(s, "crate-location-set", "%crate%", c.id);
                return true;
            }
            case "preview": {
                Player p = playerOnly(s);
                if (p == null) {
                    return true;
                }
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq preview <crate>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c != null) {
                    plugin.gui().openPreview(p, c, 0);
                }
                return true;
            }
            case "stars": {
                if (a.length < 3) {
                    Msg.send(s, "usage", "%usage%", "/sq stars <crate> <1-5>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c == null) {
                    return true;
                }
                int n;
                try {
                    n = Integer.parseInt(a[2]);
                } catch (NumberFormatException ex) {
                    Msg.send(s, "invalid-number");
                    return true;
                }
                if (n < 1 || n > 5) {
                    Msg.send(s, "invalid-number");
                    return true;
                }
                c.stars = n;
                plugin.crates().save(c);
                plugin.holograms().refresh(c);
                plugin.gui().refreshOpen();
                Msg.plain(s, "&aEstrellas de &f" + c.id + "&a: " + Text.stars(n));
                return true;
            }
            case "rewards": {
                Player p = playerOnly(s);
                if (p == null) {
                    return true;
                }
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq rewards <crate>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c != null) {
                    plugin.gui().openRewards(p, c, 0);
                }
                return true;
            }
            case "hologram": {
                Player p = playerOnly(s);
                if (p == null) {
                    return true;
                }
                if (a.length < 2) {
                    Msg.send(s, "usage", "%usage%", "/sq hologram <crate>");
                    return true;
                }
                Crate c = crateArg(s, a[1]);
                if (c != null) {
                    plugin.gui().openHolograms(p, c);
                }
                return true;
            }
            case "start": {
                Player p = playerOnly(s);
                if (p == null) {
                    return true;
                }
                String crateId = a.length >= 2 ? a[1]
                        : plugin.cfg().get("config").getString("general.start.crate", "comun");
                Crate c = crateArg(s, crateId);
                if (c == null) {
                    return true;
                }
                int amt = a.length >= 2 ? 1 : Math.max(1, plugin.cfg().get("config").getInt("general.start.amount", 1));
                int given = plugin.keys().give(p, c.keyId, amt, true);
                if (given > 0) {
                    p.sendMessage(Msg.get("key-received", "%amount%", String.valueOf(given), "%crate%", Text.color(c.name)));
                    plugin.sounds().play(p, "key-receive");
                }
                return true;
            }
            case "give": {
                if (a.length < 4) {
                    Msg.send(s, "usage", "%usage%", "/sq give <jugador> <crate> <cantidad>");
                    return true;
                }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) {
                    Msg.send(s, "unknown-player", "%player%", a[1]);
                    return true;
                }
                Crate c = crateArg(s, a[2]);
                if (c == null) {
                    return true;
                }
                int amt;
                try {
                    amt = Integer.parseInt(a[3]);
                } catch (NumberFormatException ex) {
                    Msg.send(s, "invalid-number");
                    return true;
                }
                if (amt < 1 || amt > 2304) {
                    Msg.send(s, "invalid-number");
                    return true;
                }
                plugin.keys().give(t, c.keyId, amt, true);
                t.sendMessage(Msg.get("key-received", "%amount%", String.valueOf(amt), "%crate%", Text.color(c.name)));
                plugin.sounds().play(t, "key-receive");
                Msg.send(s, "key-given", "%amount%", String.valueOf(amt), "%crate%", Text.color(c.name), "%player%", t.getName());
                return true;
            }
            case "keys": {
                Player t;
                if (a.length >= 2) {
                    if (!allowed(s, "keys-others")) {
                        Msg.send(s, "no-permission");
                        return true;
                    }
                    t = Bukkit.getPlayerExact(a[1]);
                    if (t == null) {
                        Msg.send(s, "unknown-player", "%player%", a[1]);
                        return true;
                    }
                } else {
                    t = playerOnly(s);
                    if (t == null) {
                        return true;
                    }
                }
                s.sendMessage(Msg.get("keys-header", "%player%", t.getName()));
                boolean any = false;
                for (KeyDef k : plugin.keys().all()) {
                    int n = plugin.keys().count(t, k.id);
                    int pend = plugin.data().pending(t.getUniqueId()).getOrDefault(k.id, 0);
                    if (n > 0 || pend > 0) {
                        any = true;
                        s.sendMessage(Msg.raw("keys-line", "%crate%", Text.color(k.name), "%amount%", n + (pend > 0 ? " &e(+" + pend + " pendientes)" : "")));
                    }
                }
                if (!any) {
                    s.sendMessage(Msg.raw("keys-none"));
                }
                return true;
            }
            case "claim": {
                Player p = playerOnly(s);
                if (p != null) {
                    plugin.keys().claimPending(p);
                }
                return true;
            }
            case "keyall":
                return keyall(s, a);
            default:
                help(s);
                return true;
        }
    }

    private boolean keyall(CommandSender s, String[] a) {
        if (a.length == 1) {
            plugin.keyAll().runLocal(s);
            return true;
        }
        String mode = a[1].toLowerCase(Locale.ROOT);
        switch (mode) {
            case "global":
                plugin.keyAll().runGlobal(s);
                return true;
            case "personal": {
                if (a.length < 3) {
                    Msg.send(s, "usage", "%usage%", "/sq keyall personal <jugador>");
                    return true;
                }
                Player t = Bukkit.getPlayerExact(a[2]);
                if (t == null) {
                    Msg.send(s, "unknown-player", "%player%", a[2]);
                    return true;
                }
                plugin.keyAll().runPersonal(s, t);
                return true;
            }
            case "reload":
                plugin.keyAll().reload();
                Msg.send(s, "keyall-reloaded");
                return true;
            default:
                Msg.send(s, "usage", "%usage%", "/sq keyall [global|personal <jugador>|reload]");
                return true;
        }
    }

    private void help(CommandSender s) {
        String[][] lines = {
                {"help", "/sq help", "Mostrar comandos"},
                {"menu", "/sq menu", "Abrir el panel administrativo"},
                {"start", "/sq start [crate]", "Recibir una llave personal"},
                {"give", "/sq give <jugador> <crate> <cantidad>", "Entregar llaves"},
                {"keys", "/sq keys [jugador]", "Consultar llaves"},
                {"claim", "/sq claim", "Reclamar llaves pendientes"},
                {"keyall", "/sq keyall [global|personal <jugador>|reload]", "KeyAll"},
                {"create", "/sq create <crate>", "Crear crate"},
                {"delete", "/sq delete <crate>", "Eliminar crate"},
                {"edit", "/sq edit <crate>", "Editar crate"},
                {"setcrate", "/sq setcrate <crate>", "Establecer ubicación (mira un bloque)"},
                {"preview", "/sq preview <crate>", "Vista previa"},
                {"stars", "/sq stars <crate> <1-5>", "Configurar estrellas"},
                {"rewards", "/sq rewards <crate>", "Administrar recompensas"},
                {"hologram", "/sq hologram <crate>", "Administrar hologramas"},
                {"reload", "/sq reload", "Recargar configuraciones"},
                {"save", "/sq save", "Guardar y respaldar"}
        };
        s.sendMessage(Text.color("&b&lSQUACKS &8» &fComandos de SquackSCrates &8(SQUACKS STUDIO)"));
        for (String[] l : lines) {
            if (allowed(s, l[0])) {
                s.sendMessage(Text.color(" &b" + l[1] + " &8- &7" + l[2]));
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String sub : SUBS) {
                if (allowed(s, sub) && sub.startsWith(a[0].toLowerCase(Locale.ROOT))) {
                    out.add(sub);
                }
            }
            return out;
        }
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (!SUBS.contains(sub) || !allowed(s, sub)) {
            return out;
        }
        String cur = a[a.length - 1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "delete":
            case "edit":
            case "setcrate":
            case "preview":
            case "rewards":
            case "hologram":
            case "start":
                if (a.length == 2) {
                    addCrates(out, cur);
                }
                break;
            case "stars":
                if (a.length == 2) {
                    addCrates(out, cur);
                } else if (a.length == 3) {
                    for (String n : new String[]{"1", "2", "3", "4", "5"}) {
                        if (n.startsWith(cur)) {
                            out.add(n);
                        }
                    }
                }
                break;
            case "give":
                if (a.length == 2) {
                    addPlayers(out, cur);
                } else if (a.length == 3) {
                    addCrates(out, cur);
                } else if (a.length == 4) {
                    for (String n : new String[]{"1", "5", "10", "32", "64"}) {
                        if (n.startsWith(cur)) {
                            out.add(n);
                        }
                    }
                }
                break;
            case "keys":
                if (a.length == 2 && allowed(s, "keys-others")) {
                    addPlayers(out, cur);
                }
                break;
            case "keyall":
                if (a.length == 2) {
                    for (String m : new String[]{"global", "personal", "reload"}) {
                        if (m.startsWith(cur)) {
                            out.add(m);
                        }
                    }
                } else if (a.length == 3 && a[1].equalsIgnoreCase("personal")) {
                    addPlayers(out, cur);
                }
                break;
            default:
                break;
        }
        return out;
    }

    private void addCrates(List<String> out, String cur) {
        for (String id : plugin.crates().ids()) {
            if (id.startsWith(cur)) {
                out.add(id);
            }
        }
    }

    private void addPlayers(List<String> out, String cur) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(cur)) {
                out.add(p.getName());
            }
        }
    }
}
