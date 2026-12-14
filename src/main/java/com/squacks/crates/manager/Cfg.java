package com.squacks.crates.manager;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

/** Gestiona los 10 archivos YAML: carga, guardado seguro (atomico) y respaldos. */
public class Cfg {

    public static final String[] FILES = {"config", "crates", "keys", "rewards", "animations",
            "sounds", "messages", "permissions", "keyall", "holograms"};

    private final JavaPlugin plugin;
    private final Map<String, FileConfiguration> map = new HashMap<>();

    public Cfg(JavaPlugin plugin) {
        this.plugin = plugin;
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        for (String f : FILES) {
            File file = new File(plugin.getDataFolder(), f + ".yml");
            if (!file.exists()) {
                plugin.saveResource(f + ".yml", false);
            }
        }
        reloadAll();
    }

    public void reloadAll() {
        for (String f : FILES) {
            File file = new File(plugin.getDataFolder(), f + ".yml");
            try {
                YamlConfiguration yc = new YamlConfiguration();
                yc.load(file);
                map.put(f, yc);
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "No se pudo leer " + f + ".yml (se conserva la version anterior o vacia): " + ex.getMessage());
                if (!map.containsKey(f)) {
                    map.put(f, new YamlConfiguration());
                }
            }
        }
    }

    public FileConfiguration get(String name) {
        FileConfiguration c = map.get(name);
        if (c == null) {
            c = new YamlConfiguration();
            map.put(name, c);
        }
        return c;
    }

    /** Guarda de forma atomica: escribe un temporal y lo mueve sobre el original. */
    public synchronized boolean save(String name) {
        File file = new File(plugin.getDataFolder(), name + ".yml");
        File tmp = new File(plugin.getDataFolder(), name + ".yml.tmp");
        try {
            Files.write(tmp.toPath(), get(name).saveToString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFail) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo guardar " + name + ".yml", ex);
            return false;
        }
    }

    public void saveAll() {
        for (String f : FILES) {
            save(f);
        }
    }

    /** Copia todos los YAML a backups/<fecha>/. */
    public void backup() {
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
        File dir = new File(plugin.getDataFolder(), "backups/" + stamp);
        if (!dir.mkdirs()) {
            return;
        }
        for (String f : FILES) {
            File src = new File(plugin.getDataFolder(), f + ".yml");
            if (src.exists()) {
                try {
                    Files.copy(src.toPath(), new File(dir, f + ".yml").toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ex) {
                    plugin.getLogger().warning("Respaldo fallido de " + f + ".yml: " + ex.getMessage());
                }
            }
        }
    }
}
