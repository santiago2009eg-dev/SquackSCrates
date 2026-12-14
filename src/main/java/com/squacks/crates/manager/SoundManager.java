package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.Rarity;
import com.squacks.crates.model.SoundSpec;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sonidos globales (sounds.yml) con posibilidad de sobreescribir por crate. */
public class SoundManager {

    public static final String[] ACTIONS = {"interact", "key-use", "open-start", "roulette-tick", "select",
            "reward-common", "reward-uncommon", "reward-rare", "reward-epic", "reward-legendary", "reward-mythic",
            "keyall", "key-receive", "countdown", "error", "gui-click"};

    private final SquackSCrates plugin;

    public SoundManager(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.cfg().get("sounds");
    }

    public boolean enabled() {
        return cfg().getBoolean("enabled", true);
    }

    public void setEnabled(boolean b) {
        cfg().set("enabled", b);
        plugin.cfg().save("sounds");
    }

    public SoundSpec get(String action) {
        ConfigurationSection s = cfg().getConfigurationSection("sounds." + action);
        return SoundSpec.load(s, new SoundSpec("", 1f, 1f));
    }

    public void set(String action, SoundSpec spec) {
        spec.save(cfg().createSection("sounds." + action));
        plugin.cfg().save("sounds");
    }

    public Map<String, SoundSpec> all() {
        Map<String, SoundSpec> m = new LinkedHashMap<>();
        for (String a : ACTIONS) {
            m.put(a, get(a));
        }
        return m;
    }

    public List<String> available() {
        return new ArrayList<>(cfg().getStringList("available"));
    }

    public static String rewardAction(Rarity r) {
        return "reward-" + r.name().toLowerCase();
    }

    public void play(Player p, Crate c, String action) {
        if (!enabled() || p == null) {
            return;
        }
        SoundSpec s = plugin.crates().sound(c, action);
        if (s != null) {
            s.play(p);
        }
    }

    public void play(Player p, String action) {
        play(p, null, action);
    }

    public void playAt(Location l, Crate c, String action) {
        if (!enabled()) {
            return;
        }
        SoundSpec s = plugin.crates().sound(c, action);
        if (s != null) {
            s.playAt(l);
        }
    }
}
