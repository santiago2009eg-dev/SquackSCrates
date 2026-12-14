package com.squacks.crates.model;

import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

/** Definicion de una llave (keys.yml). */
public class KeyDef {

    public final String id;
    public String name;
    public List<String> lore = new ArrayList<>();
    public Material material = Material.TRIPWIRE_HOOK;
    public boolean glow = true;

    public KeyDef(String id) {
        this.id = id;
        this.name = "&b&lLlave " + id.toUpperCase();
    }
}
