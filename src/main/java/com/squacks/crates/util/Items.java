package com.squacks.crates.util;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Constructor de items para menus y utilidades de items. */
public final class Items {

    private Items() {
    }

    public static ItemStack make(Material m, String name, String... lore) {
        return make(m, 1, name, Arrays.asList(lore), false);
    }

    public static ItemStack make(Material m, String name, List<String> lore) {
        return make(m, 1, name, lore, false);
    }

    public static ItemStack make(Material m, int amount, String name, List<String> lore, boolean glow) {
        if (m == null || m.isAir() || !m.isItem()) {
            m = Material.STONE;
        }
        ItemStack it = new ItemStack(m, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            if (name != null) {
                meta.setDisplayName(Text.color(name));
            }
            if (lore != null) {
                meta.setLore(Text.color(lore));
            }
            meta.addItemFlags(ItemFlag.values());
            if (glow) {
                addGlow(meta);
            }
            it.setItemMeta(meta);
        }
        return it;
    }

    public static ItemStack glow(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            addGlow(meta);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            it.setItemMeta(meta);
        }
        return it;
    }

    @SuppressWarnings("deprecation")
    private static void addGlow(ItemMeta meta) {
        Enchantment e = Enchantment.getByKey(NamespacedKey.minecraft("unbreaking"));
        if (e != null) {
            meta.addEnchant(e, 1, true);
        }
    }

    /** Nombre visible de un item (nombre personalizado o nombre del material). */
    public static String name(ItemStack it) {
        if (it == null) {
            return "Aire";
        }
        ItemMeta meta = it.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return meta.getDisplayName();
        }
        return "§f" + Text.pretty(it.getType().name());
    }

    public static Material mat(String s, Material def) {
        if (s == null) {
            return def;
        }
        Material m = Material.matchMaterial(s.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        if (m == null || m.isAir() || !m.isItem()) {
            return def;
        }
        return m;
    }

    /** Copia de un item con lineas extra al final del lore. */
    public static ItemStack withLore(ItemStack base, List<String> extra) {
        ItemStack it = base.clone();
        ItemMeta meta = it.getItemMeta();
        if (meta == null) {
            return it;
        }
        List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        lore.addAll(Text.color(extra));
        meta.setLore(lore);
        it.setItemMeta(meta);
        return it;
    }
}
