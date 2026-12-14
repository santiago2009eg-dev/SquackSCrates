package com.squacks.crates.fx;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.ParticleSpec;
import com.squacks.crates.model.Rarity;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Effect;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Efectos permanentes de las crates y celebraciones segun rareza. */
public class EffectManager {

    private final SquackSCrates plugin;
    private BukkitTask task;
    private int tick = 0;

    public EffectManager(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    public void start() {
        Fx.setMaxBudget(plugin.cfg().get("config").getInt("limits.max-particles-per-tick", 1800));
        final int period = Math.max(1, plugin.cfg().get("config").getInt("limits.idle-period-ticks", 2));
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            Fx.resetBudget();
            tick++;
            if (tick % period != 0) {
                return;
            }
            idle();
        }, 20L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
        }
    }

    /** Auras permanentes: solo se dibujan si hay un jugador cerca. */
    private void idle() {
        double view = plugin.cfg().get("config").getDouble("limits.idle-view-distance", 28);
        double view2 = view * view;
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        if (players.isEmpty()) {
            return;
        }
        for (Crate c : plugin.crates().all()) {
            if (!c.enabled || c.location == null || c.location.getWorld() == null || !c.idle.enabled) {
                continue;
            }
            if (tick % Math.max(1, c.idle.frequency) != 0) {
                continue;
            }
            Location center = c.location.clone().add(0.5, 0.1, 0.5);
            if (!center.getWorld().isChunkLoaded(center.getBlockX() >> 4, center.getBlockZ() >> 4)) {
                continue;
            }
            boolean near = false;
            for (Player p : players) {
                if (p.getWorld().equals(center.getWorld()) && p.getLocation().distanceSquared(center) <= view2) {
                    near = true;
                    break;
                }
            }
            if (near) {
                Fx.draw(c.idle, center, tick);
            }
        }
    }

    /** Muestra un ParticleSpec delante del jugador durante unos segundos (vista previa en el editor). */
    public void preview(Player p, ParticleSpec spec, int seconds) {
        final ParticleSpec s = spec.copy();
        s.enabled = true;
        Location base = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
        final int[] t = {0};
        final BukkitTask[] ref = new BukkitTask[1];
        ref[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!p.isOnline() || t[0] > seconds * 20) {
                ref[0].cancel();
                return;
            }
            if (t[0] % Math.max(1, s.frequency) == 0) {
                Fx.draw(s, base, t[0]);
            }
            t[0]++;
        }, 0L, 1L);
    }

    // ---------------- celebraciones ----------------

    public void celebrate(Player p, Location center, Rarity r, boolean full) {
        String hex = r.hex();
        String part = r.particle();
        int tier = r.ordinal();
        Fx.burst(center, 30 + tier * 12, 0.25 + tier * 0.05, part, hex);
        Fx.sphere(center, 1.2 + tier * 0.25, 30 + tier * 10, 0, part, hex);
        Fx.spawn(center, "FLASH", 1, 0, 0);
        if (!full) {
            return;
        }
        for (int i = 0; i < 2 + tier; i++) {
            final double h = 0.5 + i * 0.6;
            Bukkit.getScheduler().runTaskLater(plugin, () -> Fx.circle(center.clone().add(0, h, 0), 1.5, 24, 0, part, hex), i * 3L);
        }
        if (tier >= 2 && r.firework() && plugin.cfg().get("config").getBoolean("effects.fireworks", true)) {
            int max = plugin.cfg().get("config").getInt("limits.max-fireworks-per-reveal", 4);
            int n = Math.min(max, tier - 1);
            for (int i = 0; i < n; i++) {
                final int k = i;
                Bukkit.getScheduler().runTaskLater(plugin, () -> firework(center.clone().add(
                        ThreadLocalRandom.current().nextDouble(-1.5, 1.5), 0.5, ThreadLocalRandom.current().nextDouble(-1.5, 1.5)), hex, k), i * 6L);
            }
        }
        int bolts = plugin.cfg().get("config").getBoolean("effects.lightning", true) ? r.lightning() : 0;
        for (int i = 0; i < bolts; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                World w = center.getWorld();
                if (w != null) {
                    w.strikeLightningEffect(center.clone().add(ThreadLocalRandom.current().nextDouble(-2, 2), -1, ThreadLocalRandom.current().nextDouble(-2, 2)));
                }
            }, 4L + i * 8L);
        }
        if (tier >= 4) {
            Fx.spawn(center, "TOTEM_OF_UNDYING", 60, 0.6, 0.5, 0.6, 0.4, hex);
            Fx.spawn(center, "EXPLOSION_EMITTER", 1, 0, 0, 0, 0, hex);
            Fx.spawn(center, "DRAGON_BREATH", 30, 1.0, 0.3, 1.0, 0.02, hex);
            try {
                center.getWorld().playEffect(center, Effect.ENDER_SIGNAL, 0);
                center.getWorld().playEffect(center, Effect.MOBSPAWNER_FLAMES, 0);
            } catch (Throwable ignored) {
                // efecto no disponible en esta version
            }
        }
        if (p != null && plugin.cfg().get("config").getBoolean("effects.potions-on-reward", true)) {
            for (String spec : r.potions()) {
                String[] parts = spec.split(":");
                try {
                    PotionEffectType type = PotionEffectType.getByName(parts[0].trim().toUpperCase());
                    if (type != null) {
                        int dur = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 100;
                        int amp = parts.length > 2 ? Integer.parseInt(parts[2].trim()) : 0;
                        p.addPotionEffect(new PotionEffect(type, dur, amp, true, true, true));
                    }
                } catch (Exception ignored) {
                    // formato de pocion invalido
                }
            }
        }
    }

    public void firework(Location l, String hex, int variant) {
        try {
            World w = l.getWorld();
            if (w == null) {
                return;
            }
            Firework fw = w.spawn(l, Firework.class);
            FireworkMeta meta = fw.getFireworkMeta();
            FireworkEffect.Type[] types = {FireworkEffect.Type.BALL_LARGE, FireworkEffect.Type.STAR,
                    FireworkEffect.Type.BURST, FireworkEffect.Type.BALL};
            meta.addEffect(FireworkEffect.builder().with(types[variant % types.length])
                    .withColor(Fx.rgb(hex), Color.WHITE).withFade(Fx.rgb(hex)).flicker(true).trail(true).build());
            meta.setPower(0);
            fw.setFireworkMeta(meta);
            fw.detonate();
        } catch (Throwable ignored) {
            // fuegos artificiales no disponibles
        }
    }
}
