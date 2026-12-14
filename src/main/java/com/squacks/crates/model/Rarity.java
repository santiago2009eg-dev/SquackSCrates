package com.squacks.crates.model;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.util.Text;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;

/** Las seis rarezas. Los datos visibles se leen de config.yml (seccion rarities). */
public enum Rarity {
    COMMON("COMÚN", "#B8C4D6"),
    UNCOMMON("POCO COMÚN", "#5BE37D"),
    RARE("RARO", "#3FA7FF"),
    EPIC("ÉPICO", "#B455FF"),
    LEGENDARY("LEGENDARIO", "#FFC93C"),
    MYTHIC("MÍTICO", "#FF3B6B");

    private final String defName;
    private final String defColor;

    Rarity(String defName, String defColor) {
        this.defName = defName;
        this.defColor = defColor;
    }

    private ConfigurationSection sec() {
        return SquackSCrates.get().cfg().get("config").getConfigurationSection("rarities." + name());
    }

    public String displayName() {
        ConfigurationSection s = sec();
        return s == null ? defName : s.getString("name", defName);
    }

    public String hex() {
        ConfigurationSection s = sec();
        return Text.hexOf(s == null ? defColor : s.getString("color", defColor), defColor);
    }

    /** Nombre con color, listo para mostrar. */
    public String colored() {
        return Text.colorTag(hex()) + "§l" + displayName();
    }

    public String particle() {
        ConfigurationSection s = sec();
        return s == null ? "END_ROD" : s.getString("particle", "END_ROD");
    }

    public String sound() {
        ConfigurationSection s = sec();
        return s == null ? "entity.experience_orb.pickup" : s.getString("sound", "entity.experience_orb.pickup");
    }

    public boolean broadcast() {
        ConfigurationSection s = sec();
        return s != null && s.getBoolean("broadcast", false);
    }

    public boolean firework() {
        ConfigurationSection s = sec();
        return s != null && s.getBoolean("firework", false);
    }

    public int lightning() {
        ConfigurationSection s = sec();
        return s == null ? 0 : s.getInt("lightning", 0);
    }

    public List<String> potions() {
        ConfigurationSection s = sec();
        return s == null ? java.util.Collections.emptyList() : s.getStringList("potions");
    }

    public Rarity next() {
        Rarity[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public Rarity prev() {
        Rarity[] v = values();
        return v[(ordinal() + v.length - 1) % v.length];
    }

    public static Rarity parse(String s, Rarity def) {
        if (s == null) {
            return def;
        }
        try {
            return valueOf(s.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return def;
        }
    }
}
