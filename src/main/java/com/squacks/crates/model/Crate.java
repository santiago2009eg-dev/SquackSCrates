package com.squacks.crates.model;

import org.bukkit.Location;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Una crate configurada. */
public class Crate {

    public final String id;
    public String name;
    public List<String> description = new ArrayList<>();
    public Material material = Material.CHEST;
    public int stars = 1;
    public boolean enabled = true;
    public Rarity rarity = Rarity.COMMON;
    public String keyId;
    public String animation = "roulette";
    public Location location;
    public boolean rarityEffects = true;
    public ParticleSpec idle = new ParticleSpec();
    public Map<String, SoundSpec> sounds = new HashMap<>();

    public Crate(String id) {
        this.id = id;
        this.name = "&b&l" + id.toUpperCase();
        this.keyId = id;
    }
}
