package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** data.yml: llaves pendientes, historial de KeyAll, eventos procesados, llaves usadas y estadisticas. */
public class DataManager {

    private static final int MAX_EVENTS = 150;
    private static final int MAX_USED_KEYS = 20000;
    private static final int MAX_HISTORY = 60;

    private final SquackSCrates plugin;
    private final File file;
    private YamlConfiguration data = new YamlConfiguration();
    private volatile boolean dirty = false;

    public DataManager(SquackSCrates plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
        if (file.exists()) {
            try {
                data.load(file);
            } catch (Exception ex) {
                plugin.getLogger().severe("data.yml ilegible, se hace copia y se empieza vacio: " + ex.getMessage());
                try {
                    Files.copy(file.toPath(), new File(plugin.getDataFolder(), "data.yml.corrupt").toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {
                    // sin copia
                }
                data = new YamlConfiguration();
            }
        }
    }

    public synchronized void flush() {
        if (!dirty) {
            return;
        }
        dirty = false;
        File tmp = new File(plugin.getDataFolder(), "data.yml.tmp");
        try {
            Files.write(tmp.toPath(), data.saveToString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            dirty = true;
            plugin.getLogger().severe("No se pudo guardar data.yml: " + ex.getMessage());
        }
    }

    // ---------------- llaves pendientes ----------------

    public synchronized void addPending(UUID u, String keyId, int amount) {
        String p = "pending." + u + "." + keyId;
        data.set(p, data.getInt(p, 0) + amount);
        dirty = true;
    }

    /** keyId -> cantidad pendiente. */
    public synchronized Map<String, Integer> pending(UUID u) {
        Map<String, Integer> out = new LinkedHashMap<>();
        ConfigurationSection s = data.getConfigurationSection("pending." + u);
        if (s != null) {
            for (String k : s.getKeys(false)) {
                int v = s.getInt(k);
                if (v > 0) {
                    out.put(k, v);
                }
            }
        }
        return out;
    }

    public synchronized void setPending(UUID u, String keyId, int amount) {
        data.set("pending." + u + "." + keyId, amount > 0 ? amount : null);
        ConfigurationSection s = data.getConfigurationSection("pending." + u);
        if (s != null && s.getKeys(false).isEmpty()) {
            data.set("pending." + u, null);
        }
        dirty = true;
    }

    // ---------------- control de eventos KeyAll ----------------

    public synchronized boolean eventSeen(String eventId) {
        return data.contains("events." + eventId);
    }

    public synchronized void markEvent(String eventId) {
        data.set("events." + eventId + ".time", System.currentTimeMillis());
        ConfigurationSection s = data.getConfigurationSection("events");
        if (s != null && s.getKeys(false).size() > MAX_EVENTS) {
            String oldest = null;
            long best = Long.MAX_VALUE;
            for (String k : s.getKeys(false)) {
                long t = s.getLong(k + ".time", 0);
                if (t < best) {
                    best = t;
                    oldest = k;
                }
            }
            if (oldest != null) {
                data.set("events." + oldest, null);
            }
        }
        dirty = true;
    }

    public synchronized boolean delivered(String eventId, UUID u) {
        return data.getStringList("events." + eventId + ".players").contains(u.toString());
    }

    public synchronized void markDelivered(String eventId, UUID u) {
        List<String> l = new ArrayList<>(data.getStringList("events." + eventId + ".players"));
        if (!l.contains(u.toString())) {
            l.add(u.toString());
            data.set("events." + eventId + ".players", l);
            dirty = true;
        }
    }

    // ---------------- historial KeyAll ----------------

    public synchronized void addHistory(String line) {
        List<String> l = new ArrayList<>(data.getStringList("history"));
        l.add(0, line);
        while (l.size() > MAX_HISTORY) {
            l.remove(l.size() - 1);
        }
        data.set("history", l);
        data.set("last-keyall", line);
        dirty = true;
    }

    public synchronized List<String> history() {
        return new ArrayList<>(data.getStringList("history"));
    }

    public synchronized String lastKeyAll() {
        return data.getString("last-keyall", "Nunca");
    }

    // ---------------- llaves unicas usadas ----------------

    public synchronized boolean isUsed(String uid) {
        return data.getStringList("used-keys").contains(uid);
    }

    public synchronized void markUsed(String uid) {
        List<String> l = new ArrayList<>(data.getStringList("used-keys"));
        l.add(uid);
        while (l.size() > MAX_USED_KEYS) {
            l.remove(0);
        }
        data.set("used-keys", l);
        dirty = true;
    }

    // ---------------- estadisticas ----------------

    public synchronized void statOpen(String crateId, String rarity, UUID u, String playerName) {
        data.set("stats.total-opens", data.getInt("stats.total-opens", 0) + 1);
        data.set("stats.opens." + crateId, data.getInt("stats.opens." + crateId, 0) + 1);
        data.set("stats.rarities." + rarity, data.getInt("stats.rarities." + rarity, 0) + 1);
        data.set("stats.players." + u + ".name", playerName);
        data.set("stats.players." + u + ".opens", data.getInt("stats.players." + u + ".opens", 0) + 1);
        dirty = true;
    }

    public synchronized void statKeys(String keyId, int amount) {
        data.set("stats.keys-given." + keyId, data.getInt("stats.keys-given." + keyId, 0) + amount);
        data.set("stats.total-keys", data.getInt("stats.total-keys", 0) + amount);
        dirty = true;
    }

    public synchronized int statInt(String path) {
        return data.getInt("stats." + path, 0);
    }

    /** Top de jugadores por aperturas: lista de {nombre, aperturas}. */
    public synchronized List<String[]> topPlayers(int n) {
        List<String[]> all = new ArrayList<>();
        ConfigurationSection s = data.getConfigurationSection("stats.players");
        if (s != null) {
            for (String k : s.getKeys(false)) {
                all.add(new String[]{s.getString(k + ".name", k), String.valueOf(s.getInt(k + ".opens", 0))});
            }
        }
        all.sort((a, b) -> Integer.parseInt(b[1]) - Integer.parseInt(a[1]));
        return all.size() > n ? new ArrayList<>(all.subList(0, n)) : all;
    }
}
