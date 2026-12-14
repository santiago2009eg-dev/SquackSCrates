package com.squacks.crates.model;

import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.Locale;

/** Sonido configurable (clave de sonido de Minecraft + volumen + tono). */
public class SoundSpec {

    public String key;
    public float volume;
    public float pitch;

    public SoundSpec(String key, float volume, float pitch) {
        this.key = key;
        this.volume = volume;
        this.pitch = pitch;
    }

    public SoundSpec copy() {
        return new SoundSpec(key, volume, pitch);
    }

    public static SoundSpec load(ConfigurationSection s, SoundSpec def) {
        if (s == null) {
            return def;
        }
        return new SoundSpec(s.getString("sound", def == null ? "" : def.key),
                (float) s.getDouble("volume", def == null ? 1.0 : def.volume),
                (float) s.getDouble("pitch", def == null ? 1.0 : def.pitch));
    }

    public void save(ConfigurationSection s) {
        s.set("sound", key);
        s.set("volume", (double) volume);
        s.set("pitch", (double) pitch);
    }

    public static String norm(String k) {
        k = k.trim().toLowerCase(Locale.ROOT);
        if (!k.contains(".")) {
            k = k.replace('_', '.');
        }
        return k;
    }

    public void play(Player p) {
        if (key == null || key.isEmpty() || p == null) {
            return;
        }
        try {
            p.playSound(p.getLocation(), norm(key), volume, pitch);
        } catch (Throwable ignored) {
            // sonido invalido: se ignora sin romper el flujo
        }
    }

    public void playAt(Location l) {
        if (key == null || key.isEmpty() || l == null || l.getWorld() == null) {
            return;
        }
        try {
            l.getWorld().playSound(l, norm(key), volume, pitch);
        } catch (Throwable ignored) {
            // sonido invalido
        }
    }
}
