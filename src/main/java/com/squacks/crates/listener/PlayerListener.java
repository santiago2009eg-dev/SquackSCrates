package com.squacks.crates.listener;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.WorldLoadEvent;

/** Conexion/desconexion: llaves pendientes, premios en curso y hologramas. */
public class PlayerListener implements Listener {

    private final SquackSCrates plugin;

    public PlayerListener(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && !plugin.data().pending(p.getUniqueId()).isEmpty()) {
                plugin.keys().claimPending(p);
            }
        }, 40L);
    }

    /** Protege contra desconexiones: si estaba abriendo una crate, el premio se entrega igualmente. */
    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.anims().quit(e.getPlayer());
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        for (Crate c : plugin.crates().all()) {
            if (c.location != null && c.location.getWorld() != null && c.location.getWorld().equals(e.getWorld())
                    && (c.location.getBlockX() >> 4) == e.getChunk().getX() && (c.location.getBlockZ() >> 4) == e.getChunk().getZ()) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.holograms().refresh(c), 5L);
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            plugin.crates().load();
            plugin.holograms().refreshAll();
        }, 20L);
    }
}
