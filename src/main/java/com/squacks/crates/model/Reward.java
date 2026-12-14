package com.squacks.crates.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Una recompensa de una crate. */
public class Reward {

    public final String id;
    public ItemStack item;
    public double weight = 10;
    public Rarity rarity = Rarity.COMMON;
    public boolean giveItem = true;
    public List<String> commands = new ArrayList<>();
    public String message = "";
    public SoundSpec sound;
    /** null = segun la rareza */
    public Boolean broadcast;

    public Reward(String id, ItemStack item) {
        this.id = id;
        this.item = item;
    }

    public boolean shouldBroadcast() {
        return broadcast != null ? broadcast : rarity.broadcast();
    }
}
