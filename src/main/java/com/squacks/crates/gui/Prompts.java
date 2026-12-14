package com.squacks.crates.gui;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Formularios por chat: el siguiente mensaje del jugador se captura como respuesta. */
public class Prompts implements Listener {

    private static final class Pending {
        Consumer<String> callback;
        Runnable cancel;
        BukkitTask timeout;
    }

    private final SquackSCrates plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();

    public Prompts(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    public boolean has(Player p) {
        synchronized (pending) {
            return pending.containsKey(p.getUniqueId());
        }
    }

    public void ask(Player p, String question, Consumer<String> callback, Runnable onCancel) {
        p.closeInventory();
        Pending pe = new Pending();
        pe.callback = callback;
        pe.cancel = onCancel;
        pe.timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Pending removed;
            synchronized (pending) {
                removed = pending.remove(p.getUniqueId());
            }
            if (removed != null && p.isOnline()) {
                Msg.send(p, "gui-cancelled");
                if (removed.cancel != null) {
                    removed.cancel.run();
                }
            }
        }, 20L * 90);
        synchronized (pending) {
            Pending old = pending.put(p.getUniqueId(), pe);
            if (old != null && old.timeout != null) {
                old.timeout.cancel();
            }
        }
        p.sendMessage("");
        Msg.plain(p, "&f" + question);
        Msg.send(p, "gui-prompt-cancel");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent e) {
        Pending pe;
        synchronized (pending) {
            pe = pending.remove(e.getPlayer().getUniqueId());
        }
        if (pe == null) {
            return;
        }
        e.setCancelled(true);
        if (pe.timeout != null) {
            pe.timeout.cancel();
        }
        final String msg = e.getMessage().trim();
        final Player p = e.getPlayer();
        final Pending fpe = pe;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (msg.equalsIgnoreCase("cancelar") || msg.equalsIgnoreCase("cancel")) {
                Msg.send(p, "gui-cancelled");
                if (fpe.cancel != null) {
                    fpe.cancel.run();
                }
                return;
            }
            try {
                fpe.callback.accept(msg);
            } catch (Exception ex) {
                plugin.getLogger().warning("Error procesando respuesta de chat: " + ex);
                Msg.send(p, "gui-invalid-value");
                if (fpe.cancel != null) {
                    fpe.cancel.run();
                }
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Pending pe;
        synchronized (pending) {
            pe = pending.remove(e.getPlayer().getUniqueId());
        }
        if (pe != null && pe.timeout != null) {
            pe.timeout.cancel();
        }
    }

    public static String stripPrompt(String s) {
        return Text.strip(s);
    }
}
