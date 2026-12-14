package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Rarity;
import com.squacks.crates.model.Reward;
import com.squacks.crates.model.SoundSpec;
import com.squacks.crates.util.Items;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** Recompensas por crate (rewards.yml) y seleccion aleatoria ponderada. */
public class RewardManager {

    private final SquackSCrates plugin;
    private final Map<String, List<Reward>> cache = new HashMap<>();
    private final Random random = new SecureRandom();

    public RewardManager(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    public void clearCache() {
        cache.clear();
    }

    public void forget(String crateId) {
        cache.remove(crateId);
    }

    public synchronized List<Reward> list(String crateId) {
        List<Reward> l = cache.get(crateId);
        if (l == null) {
            l = load(crateId);
            cache.put(crateId, l);
        }
        return l;
    }

    private List<Reward> load(String crateId) {
        List<Reward> out = new ArrayList<>();
        ConfigurationSection root = plugin.cfg().get("rewards").getConfigurationSection("rewards." + crateId);
        if (root == null) {
            return out;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            try {
                Reward r = read(id, s);
                if (r != null) {
                    out.add(r);
                }
            } catch (Exception ex) {
                plugin.getLogger().warning("Recompensa invalida " + crateId + "/" + id + ": " + ex.getMessage());
            }
        }
        return out;
    }

    @SuppressWarnings("deprecation")
    private Reward read(String id, ConfigurationSection s) {
        ItemStack item = null;
        if (s.isItemStack("item")) {
            item = s.getItemStack("item");
        }
        if (item == null) {
            Material m = Items.mat(s.getString("material", "STONE"), Material.STONE);
            item = new ItemStack(m, Math.max(1, Math.min(64, s.getInt("amount", 1))));
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (s.contains("name")) {
                    meta.setDisplayName(com.squacks.crates.util.Text.color(s.getString("name")));
                }
                if (s.contains("lore")) {
                    meta.setLore(com.squacks.crates.util.Text.color(s.getStringList("lore")));
                }
                ConfigurationSection en = s.getConfigurationSection("enchants");
                if (en != null) {
                    for (String k : en.getKeys(false)) {
                        Enchantment e = Enchantment.getByKey(NamespacedKey.minecraft(k.toLowerCase(Locale.ROOT)));
                        if (e != null) {
                            meta.addEnchant(e, en.getInt(k), true);
                        } else {
                            plugin.getLogger().warning("Encantamiento desconocido: " + k);
                        }
                    }
                }
                item.setItemMeta(meta);
            }
        }
        if (item == null || item.getType().isAir()) {
            return null;
        }
        Reward r = new Reward(id, item);
        r.weight = Math.max(0.0001, s.getDouble("weight", 10));
        r.rarity = Rarity.parse(s.getString("rarity"), Rarity.COMMON);
        r.giveItem = s.getBoolean("give-item", true);
        r.commands = new ArrayList<>(s.getStringList("commands"));
        r.message = s.getString("message", "");
        if (s.isConfigurationSection("sound")) {
            r.sound = SoundSpec.load(s.getConfigurationSection("sound"), null);
        }
        if (s.contains("broadcast")) {
            r.broadcast = s.getBoolean("broadcast");
        }
        return r;
    }

    public synchronized void save(String crateId) {
        FileConfiguration cfg = plugin.cfg().get("rewards");
        String base = "rewards." + crateId;
        cfg.set(base, null);
        for (Reward r : list(crateId)) {
            String p = base + "." + r.id;
            cfg.set(p + ".item", r.item);
            cfg.set(p + ".weight", r.weight);
            cfg.set(p + ".rarity", r.rarity.name());
            cfg.set(p + ".give-item", r.giveItem);
            if (!r.commands.isEmpty()) {
                cfg.set(p + ".commands", r.commands);
            }
            if (r.message != null && !r.message.isEmpty()) {
                cfg.set(p + ".message", r.message);
            }
            if (r.sound != null) {
                r.sound.save(cfg.createSection(p + ".sound"));
            }
            if (r.broadcast != null) {
                cfg.set(p + ".broadcast", r.broadcast);
            }
        }
        plugin.cfg().save("rewards");
        com.squacks.crates.model.Crate c = plugin.crates().get(crateId);
        if (c != null) {
            plugin.holograms().refresh(c);
        }
        plugin.gui().refreshPreviews(crateId);
    }

    public synchronized Reward add(String crateId, ItemStack item) {
        List<Reward> l = list(crateId);
        int n = 1;
        while (get(crateId, "r" + n) != null) {
            n++;
        }
        Reward r = new Reward("r" + n, item.clone());
        l.add(r);
        save(crateId);
        return r;
    }

    public synchronized void remove(String crateId, String rewardId) {
        list(crateId).removeIf(r -> r.id.equals(rewardId));
        save(crateId);
    }

    public Reward get(String crateId, String rewardId) {
        for (Reward r : list(crateId)) {
            if (r.id.equals(rewardId)) {
                return r;
            }
        }
        return null;
    }

    public double totalWeight(String crateId) {
        double t = 0;
        for (Reward r : list(crateId)) {
            t += r.weight;
        }
        return t;
    }

    /** Probabilidad real (%) usada por el sistema. */
    public double percent(String crateId, Reward r) {
        double t = totalWeight(crateId);
        return t <= 0 ? 0 : r.weight / t * 100.0;
    }

    /** Seleccion ponderada con SecureRandom. */
    public Reward pick(String crateId) {
        List<Reward> l = list(crateId);
        double total = 0;
        for (Reward r : l) {
            if (r.weight > 0) {
                total += r.weight;
            }
        }
        if (l.isEmpty() || total <= 0) {
            return null;
        }
        double roll = random.nextDouble() * total;
        double acc = 0;
        Reward last = null;
        for (Reward r : l) {
            if (r.weight <= 0) {
                continue;
            }
            acc += r.weight;
            last = r;
            if (roll < acc) {
                return r;
            }
        }
        return last;
    }

    /** Muestra aleatoria ponderada para animaciones (no es el premio). */
    public Reward sample(String crateId) {
        return pick(crateId);
    }

    /** Problemas detectados en la configuracion de las recompensas de una crate. */
    public List<String> validate(String crateId) {
        List<String> problems = new ArrayList<>();
        List<Reward> l = list(crateId);
        if (l.isEmpty()) {
            problems.add("La crate no tiene recompensas.");
        }
        Map<String, Integer> seen = new LinkedHashMap<>();
        for (Reward r : l) {
            if (r.weight <= 0) {
                problems.add("La recompensa " + r.id + " tiene peso invalido.");
            }
            if (r.item == null || r.item.getType().isAir()) {
                problems.add("La recompensa " + r.id + " no tiene item.");
            }
            seen.merge(r.id, 1, Integer::sum);
        }
        for (Map.Entry<String, Integer> e : seen.entrySet()) {
            if (e.getValue() > 1) {
                problems.add("ID de recompensa duplicado: " + e.getKey());
            }
        }
        return problems;
    }
}
