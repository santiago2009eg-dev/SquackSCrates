package com.squacks.crates.fx;

import com.squacks.crates.model.ParticleSpec;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Primitivas de particulas con presupuesto por tick (anti-lag) y compatibilidad de nombres 1.20 / 1.21. */
public final class Fx {

    private static final String[][] ALIASES = {
            {"REDSTONE", "DUST"}, {"SPELL_WITCH", "WITCH"}, {"EXPLOSION_NORMAL", "POOF"},
            {"EXPLOSION_LARGE", "EXPLOSION"}, {"EXPLOSION_HUGE", "EXPLOSION_EMITTER"},
            {"FIREWORKS_SPARK", "FIREWORK"}, {"VILLAGER_HAPPY", "HAPPY_VILLAGER"},
            {"ENCHANTMENT_TABLE", "ENCHANT"}, {"SMOKE_NORMAL", "SMOKE"}, {"SMOKE_LARGE", "LARGE_SMOKE"},
            {"CRIT_MAGIC", "ENCHANTED_HIT"}, {"SPELL_MOB", "ENTITY_EFFECT"}, {"SPELL", "EFFECT"},
            {"SPELL_INSTANT", "INSTANT_EFFECT"}, {"TOTEM", "TOTEM_OF_UNDYING"}, {"DRIP_WATER", "DRIPPING_WATER"},
            {"DRIP_LAVA", "DRIPPING_LAVA"}, {"WATER_SPLASH", "SPLASH"}, {"WATER_BUBBLE", "BUBBLE"},
            {"VILLAGER_ANGRY", "ANGRY_VILLAGER"}, {"BLOCK_CRACK", "BLOCK"}, {"ITEM_CRACK", "ITEM"},
            {"SUSPENDED", "UNDERWATER"}, {"SWEEP_ATTACK", "SWEEP_ATTACK"}
    };

    private static final Map<String, Particle> CACHE = new HashMap<>();
    private static int budget = 0;
    private static int maxBudget = 1800;

    private Fx() {
    }

    public static void setMaxBudget(int max) {
        maxBudget = Math.max(100, max);
    }

    /** Se llama una vez por tick. */
    public static void resetBudget() {
        budget = 0;
    }

    public static Particle particle(String name) {
        if (name == null) {
            return null;
        }
        String key = name.trim().toUpperCase(Locale.ROOT);
        if (CACHE.containsKey(key)) {
            return CACHE.get(key);
        }
        Particle found = tryParticle(key);
        if (found == null) {
            for (String[] pair : ALIASES) {
                if (pair[0].equals(key)) {
                    found = tryParticle(pair[1]);
                } else if (pair[1].equals(key)) {
                    found = tryParticle(pair[0]);
                }
                if (found != null) {
                    break;
                }
            }
        }
        CACHE.put(key, found);
        return found;
    }

    private static Particle tryParticle(String n) {
        try {
            return Particle.valueOf(n);
        } catch (Throwable t) {
            return null;
        }
    }

    public static Color rgb(String hex) {
        try {
            String h = hex == null ? "#FFFFFF" : hex.replace("#", "");
            return Color.fromRGB(Integer.parseInt(h.substring(0, 2), 16),
                    Integer.parseInt(h.substring(2, 4), 16), Integer.parseInt(h.substring(4, 6), 16));
        } catch (Exception ex) {
            return Color.WHITE;
        }
    }

    /** Dibuja particulas. Respeta el presupuesto por tick. count==0 usa los offsets como direccion. */
    public static void spawn(Location l, String name, int count, double ox, double oy, double oz, double speed, String hex) {
        if (l == null || l.getWorld() == null) {
            return;
        }
        int cost = Math.max(1, count);
        if (budget + cost > maxBudget) {
            return;
        }
        Particle p = particle(name);
        if (p == null) {
            return;
        }
        Object data = null;
        Class<?> dt = p.getDataType();
        try {
            if (dt != null && dt != Void.class) {
                if (dt == Particle.DustOptions.class) {
                    data = new Particle.DustOptions(rgb(hex), 1.3f);
                } else if (dt == Particle.DustTransition.class) {
                    data = new Particle.DustTransition(rgb(hex), Color.WHITE, 1.3f);
                } else if (dt == ItemStack.class) {
                    data = new ItemStack(Material.DIAMOND);
                } else if (dt == BlockData.class) {
                    data = Material.GOLD_BLOCK.createBlockData();
                } else if (dt == Color.class) {
                    data = rgb(hex);
                } else if (dt == Float.class) {
                    data = 0f;
                } else if (dt == Integer.class) {
                    data = 0;
                } else {
                    return;
                }
            }
            budget += cost;
            World w = l.getWorld();
            w.spawnParticle(p, l, count, ox, oy, oz, speed, data);
        } catch (Throwable ignored) {
            // particula incompatible con esta version: se ignora
        }
    }

    public static void spawn(Location l, String name, int count, double off, double speed) {
        spawn(l, name, count, off, off, off, speed, "#FFFFFF");
    }

    public static void spawn(Location l, String name, int count, double off, double speed, String hex) {
        spawn(l, name, count, off, off, off, speed, hex);
    }

    // ---------------- formas ----------------

    public static void circle(Location c, double r, int pts, double rot, String particle, String hex) {
        for (int i = 0; i < pts; i++) {
            double a = rot + 2 * Math.PI * i / pts;
            spawn(c.clone().add(Math.cos(a) * r, 0, Math.sin(a) * r), particle, 1, 0, 0, 0, 0, hex);
        }
    }

    public static void helix(Location c, double r, double h, int pts, double rot, String particle, String hex) {
        for (int i = 0; i < pts; i++) {
            double t = (double) i / pts;
            double a = rot + t * Math.PI * 4;
            double y = t * h;
            spawn(c.clone().add(Math.cos(a) * r, y, Math.sin(a) * r), particle, 1, 0, 0, 0, 0, hex);
            spawn(c.clone().add(Math.cos(a + Math.PI) * r, y, Math.sin(a + Math.PI) * r), particle, 1, 0, 0, 0, 0, hex);
        }
    }

    public static void sphere(Location c, double r, int pts, double rot, String particle, String hex) {
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < pts; i++) {
            double y = 1 - (2.0 * i / Math.max(1, pts - 1));
            double rad = Math.sqrt(Math.max(0, 1 - y * y));
            double a = golden * i + rot;
            spawn(c.clone().add(Math.cos(a) * rad * r, y * r, Math.sin(a) * rad * r), particle, 1, 0, 0, 0, 0, hex);
        }
    }

    public static void dome(Location c, double r, int pts, double rot, String particle, String hex) {
        double golden = Math.PI * (3 - Math.sqrt(5));
        for (int i = 0; i < pts; i++) {
            double y = (double) i / Math.max(1, pts - 1);
            double rad = Math.sqrt(Math.max(0, 1 - y * y));
            double a = golden * i + rot;
            spawn(c.clone().add(Math.cos(a) * rad * r, y * r, Math.sin(a) * rad * r), particle, 1, 0, 0, 0, 0, hex);
        }
    }

    public static void line(Location a, Location b, double step, String particle, String hex) {
        double dist = a.distance(b);
        if (dist < 0.01) {
            return;
        }
        int n = (int) Math.min(80, dist / step);
        for (int i = 0; i <= n; i++) {
            double t = n == 0 ? 0 : (double) i / n;
            spawn(a.clone().add((b.getX() - a.getX()) * t, (b.getY() - a.getY()) * t, (b.getZ() - a.getZ()) * t),
                    particle, 1, 0, 0, 0, 0, hex);
        }
    }

    public static void beam(Location base, double h, double step, String particle, String hex) {
        line(base, base.clone().add(0, h, 0), step, particle, hex);
    }

    public static void burst(Location c, int n, double speed, String particle, String hex) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < n; i++) {
            double x = r.nextDouble(-1, 1);
            double y = r.nextDouble(-0.2, 1);
            double z = r.nextDouble(-1, 1);
            double len = Math.sqrt(x * x + y * y + z * z);
            if (len < 0.001) {
                continue;
            }
            spawn(c, particle, 0, x / len, y / len, z / len, speed, hex);
        }
    }

    /** Dibuja un frame de un ParticleSpec alrededor de center. */
    public static void draw(ParticleSpec s, Location center, int tick) {
        if (s == null || !s.enabled) {
            return;
        }
        double rot = tick * 0.12;
        int n = s.count;
        String p = s.type;
        String col = s.color;
        switch (s.style.toUpperCase(Locale.ROOT)) {
            case "HELIX":
                helix(center, s.radius, s.height, n, rot, p, col);
                break;
            case "SPHERE":
                sphere(center.clone().add(0, s.height / 2, 0), s.radius, n, rot, p, col);
                break;
            case "RINGS": {
                int rings = 3;
                for (int k = 0; k < rings; k++) {
                    double y = ((tick * 0.05 + (double) k / rings) % 1.0) * s.height;
                    circle(center.clone().add(0, y, 0), s.radius, Math.max(6, n / rings), rot, p, col);
                }
                break;
            }
            case "TORNADO": {
                for (int i = 0; i < n; i++) {
                    double t = (double) i / n;
                    double a = rot * 2 + t * Math.PI * 6;
                    double rr = s.radius * (0.25 + t * 0.9);
                    spawn(center.clone().add(Math.cos(a) * rr, t * s.height, Math.sin(a) * rr), p, 1, 0, 0, 0, 0, col);
                }
                break;
            }
            case "STAR": {
                double[][] pts = new double[5][2];
                for (int k = 0; k < 5; k++) {
                    double a = rot + k * 2 * Math.PI / 5;
                    pts[k][0] = Math.cos(a) * s.radius;
                    pts[k][1] = Math.sin(a) * s.radius;
                }
                Location base = center.clone().add(0, s.height / 2, 0);
                for (int k = 0; k < 5; k++) {
                    int j = (k + 2) % 5;
                    line(base.clone().add(pts[k][0], 0, pts[k][1]), base.clone().add(pts[j][0], 0, pts[j][1]), 0.3, p, col);
                }
                break;
            }
            case "RAIN": {
                ThreadLocalRandom r = ThreadLocalRandom.current();
                for (int i = 0; i < n; i++) {
                    double a = r.nextDouble(0, Math.PI * 2);
                    double rr = Math.sqrt(r.nextDouble()) * s.radius;
                    spawn(center.clone().add(Math.cos(a) * rr, r.nextDouble(0.2, s.height), Math.sin(a) * rr), p, 1, 0, 0, 0, 0, col);
                }
                break;
            }
            case "DOME":
                dome(center, s.radius, n, rot, p, col);
                break;
            case "VORTEX": {
                for (int i = 0; i < n; i++) {
                    double t = (double) i / n;
                    double a = rot * 3 + t * Math.PI * 8;
                    double rr = s.radius * (1 - t * 0.85);
                    spawn(center.clone().add(Math.cos(a) * rr, t * s.height, Math.sin(a) * rr), p, 1, 0, 0, 0, s.speed * 0.05, col);
                }
                break;
            }
            case "BURST":
                burst(center.clone().add(0, s.height / 2, 0), n, Math.max(0.05, s.speed), p, col);
                break;
            case "BEAM": {
                int beams = Math.max(1, Math.min(6, n / 4));
                for (int k = 0; k < beams; k++) {
                    double a = rot + k * 2 * Math.PI / beams;
                    beam(center.clone().add(Math.cos(a) * s.radius, 0, Math.sin(a) * s.radius), s.height, 0.5, p, col);
                }
                break;
            }
            case "CIRCLE":
            default:
                circle(center.clone().add(0, s.height / 2, 0), s.radius, n, rot, p, col);
                break;
        }
    }
}
