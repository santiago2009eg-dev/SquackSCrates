package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.ParticleSpec;
import com.squacks.crates.model.Rarity;
import com.squacks.crates.model.SoundSpec;
import com.squacks.crates.util.Items;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Carga, guarda, crea y elimina crates (crates.yml). */
public class CrateManager {

    private final SquackSCrates plugin;
    private final Map<String, Crate> crates = new LinkedHashMap<>();
    private final Map<String, Crate> byLoc = new LinkedHashMap<>();

    public CrateManager(SquackSCrates plugin) {
        this.plugin = plugin;
        load();
    }

    public static String locKey(Location l) {
        return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ();
    }

    public synchronized void load() {
        crates.clear();
        FileConfiguration cfg = plugin.cfg().get("crates");
        ConfigurationSection root = cfg.getConfigurationSection("crates");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection s = root.getConfigurationSection(id);
                if (s == null) {
                    continue;
                }
                try {
                    crates.put(id, read(id, s));
                } catch (Exception ex) {
                    plugin.getLogger().warning("Crate '" + id + "' invalida, se omite: " + ex.getMessage());
                }
            }
        }
        reindex();
    }

    private Crate read(String id, ConfigurationSection s) {
        Crate c = new Crate(id);
        c.name = s.getString("name", c.name);
        List<String> d = s.getStringList("description");
        if (d.isEmpty() && s.isString("description")) {
            d = new ArrayList<>();
            d.add(s.getString("description"));
        }
        c.description = new ArrayList<>(d);
        c.material = Items.mat(s.getString("material", "CHEST"), Material.CHEST);
        c.stars = Math.max(1, Math.min(5, s.getInt("stars", 1)));
        c.enabled = s.getBoolean("enabled", true);
        c.rarity = Rarity.parse(s.getString("rarity"), Rarity.COMMON);
        c.keyId = s.getString("key", id);
        c.animation = s.getString("animation", "roulette");
        ConfigurationSection loc = s.getConfigurationSection("location");
        if (loc != null) {
            World w = Bukkit.getWorld(loc.getString("world", ""));
            if (w != null) {
                c.location = new Location(w, loc.getInt("x"), loc.getInt("y"), loc.getInt("z"));
            } else {
                plugin.getLogger().warning("Crate '" + id + "': el mundo '" + loc.getString("world") + "' no esta cargado.");
            }
        }
        ConfigurationSection fx = s.getConfigurationSection("effects");
        if (fx != null) {
            c.rarityEffects = fx.getBoolean("rarity-effects", true);
            c.idle = ParticleSpec.load(fx.getConfigurationSection("idle"), c.idle);
        }
        ConfigurationSection snd = s.getConfigurationSection("sounds");
        if (snd != null) {
            for (String k : snd.getKeys(false)) {
                c.sounds.put(k, SoundSpec.load(snd.getConfigurationSection(k), null));
            }
        }
        return c;
    }

    public synchronized void save(Crate c) {
        FileConfiguration cfg = plugin.cfg().get("crates");
        String p = "crates." + c.id;
        cfg.set(p, null);
        cfg.set(p + ".name", c.name);
        cfg.set(p + ".description", c.description);
        cfg.set(p + ".material", c.material.name());
        cfg.set(p + ".stars", c.stars);
        cfg.set(p + ".enabled", c.enabled);
        cfg.set(p + ".rarity", c.rarity.name());
        cfg.set(p + ".key", c.keyId);
        cfg.set(p + ".animation", c.animation);
        if (c.location != null && c.location.getWorld() != null) {
            cfg.set(p + ".location.world", c.location.getWorld().getName());
            cfg.set(p + ".location.x", c.location.getBlockX());
            cfg.set(p + ".location.y", c.location.getBlockY());
            cfg.set(p + ".location.z", c.location.getBlockZ());
        }
        cfg.set(p + ".effects.rarity-effects", c.rarityEffects);
        c.idle.save(cfg.createSection(p + ".effects.idle"));
        for (Map.Entry<String, SoundSpec> e : c.sounds.entrySet()) {
            e.getValue().save(cfg.createSection(p + ".sounds." + e.getKey()));
        }
        plugin.cfg().save("crates");
        reindex();
    }

    private void reindex() {
        byLoc.clear();
        for (Crate c : crates.values()) {
            if (c.location != null && c.location.getWorld() != null) {
                byLoc.put(locKey(c.location), c);
            }
        }
    }

    public Crate get(String id) {
        return id == null ? null : crates.get(id.toLowerCase());
    }

    public Crate at(Location l) {
        if (l == null || l.getWorld() == null) {
            return null;
        }
        return byLoc.get(locKey(l));
    }

    public List<Crate> all() {
        return new ArrayList<>(crates.values());
    }

    public List<String> ids() {
        return new ArrayList<>(crates.keySet());
    }

    public Crate create(String id) {
        Crate c = new Crate(id);
        crates.put(id, c);
        save(c);
        return c;
    }

    public synchronized void delete(String id) {
        Crate c = crates.remove(id);
        if (c == null) {
            return;
        }
        plugin.cfg().get("crates").set("crates." + id, null);
        plugin.cfg().get("rewards").set("rewards." + id, null);
        plugin.cfg().get("holograms").set("holograms.crates." + id, null);
        plugin.cfg().save("crates");
        plugin.cfg().save("rewards");
        plugin.cfg().save("holograms");
        plugin.rewards().forget(id);
        plugin.holograms().remove(c);
        reindex();
    }

    public void setLocation(Crate c, Location l) {
        c.location = l == null ? null : l.getBlock().getLocation();
        save(c);
        plugin.holograms().refresh(c);
    }

    public SoundSpec sound(Crate c, String action) {
        if (c != null && c.sounds.containsKey(action)) {
            return c.sounds.get(action);
        }
        return plugin.sounds().get(action);
    }
}
