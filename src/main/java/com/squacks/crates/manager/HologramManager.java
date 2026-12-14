package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Hologramas propios (armor stands) con soporte opcional de DecentHolograms (via reflexion). */
public class HologramManager {

    public static class HoloCfg {
        public boolean enabled = true;
        public double height = 2.7;
        public List<String> lines = new ArrayList<>();
    }

    private final SquackSCrates plugin;
    private final Map<String, List<UUID>> stands = new HashMap<>();
    private final Map<String, String> decentNames = new HashMap<>();
    private BukkitTask updateTask;
    private BukkitTask actionBarTask;

    public HologramManager(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    public void start() {
        int secs = Math.max(5, plugin.cfg().get("config").getInt("holograms.update-seconds", 60));
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshAll, 40L, secs * 20L);
        if (plugin.cfg().get("config").getBoolean("holograms.actionbar-keys", true)) {
            actionBarTask = Bukkit.getScheduler().runTaskTimer(plugin, this::actionBars, 40L, 20L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, this::refreshAll, 20L);
    }

    public void stop() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        if (actionBarTask != null) {
            actionBarTask.cancel();
        }
        removeAll();
    }

    // ---------------- configuracion ----------------

    public HoloCfg get(String crateId) {
        FileConfiguration f = plugin.cfg().get("holograms");
        HoloCfg h = new HoloCfg();
        ConfigurationSection def = f.getConfigurationSection("holograms.default");
        if (def != null) {
            h.enabled = def.getBoolean("enabled", true);
            h.height = def.getDouble("height", 2.7);
            h.lines = new ArrayList<>(def.getStringList("lines"));
        }
        ConfigurationSection s = f.getConfigurationSection("holograms.crates." + crateId);
        if (s != null) {
            h.enabled = s.getBoolean("enabled", h.enabled);
            h.height = s.getDouble("height", h.height);
            if (s.contains("lines")) {
                h.lines = new ArrayList<>(s.getStringList("lines"));
            }
        }
        return h;
    }

    public void save(String crateId, HoloCfg h) {
        String p = "holograms.crates." + crateId;
        FileConfiguration f = plugin.cfg().get("holograms");
        f.set(p + ".enabled", h.enabled);
        f.set(p + ".height", h.height);
        f.set(p + ".lines", h.lines);
        plugin.cfg().save("holograms");
        Crate c = plugin.crates().get(crateId);
        if (c != null) {
            refresh(c);
        }
    }

    // ---------------- proveedor ----------------

    private boolean useDecent() {
        String prov = plugin.cfg().get("config").getString("holograms.provider", "AUTO").toUpperCase();
        if ("BUILTIN".equals(prov)) {
            return false;
        }
        boolean present = Bukkit.getPluginManager().getPlugin("DecentHolograms") != null
                && Bukkit.getPluginManager().isPluginEnabled("DecentHolograms");
        return present;
    }

    private List<String> render(Crate c, HoloCfg h) {
        List<String> out = new ArrayList<>();
        String key = plugin.keys().get(c.keyId) == null ? c.keyId : Text.color(plugin.keys().get(c.keyId).name);
        for (String raw : h.lines) {
            if (raw.contains("%keys%")) {
                continue; // dato por jugador: se muestra en la action bar
            }
            out.add(Text.color(Text.replace(raw,
                    "%name%", Text.color(c.name),
                    "%stars%", Text.stars(c.stars),
                    "%rarity%", c.rarity.colored(),
                    "%key%", key,
                    "%rewards%", String.valueOf(plugin.rewards().list(c.id).size()),
                    "%crate_id%", c.id)));
        }
        return out;
    }

    // ---------------- ciclo de vida ----------------

    public void refreshAll() {
        for (Crate c : plugin.crates().all()) {
            refresh(c);
        }
    }

    public void refresh(Crate c) {
        remove(c);
        HoloCfg h = get(c.id);
        if (!h.enabled || !c.enabled || c.location == null || c.location.getWorld() == null) {
            return;
        }
        Location base = c.location.clone().add(0.5, h.height, 0.5);
        if (!base.getChunk().isLoaded()) {
            return;
        }
        List<String> lines = render(c, h);
        if (lines.isEmpty()) {
            return;
        }
        if (useDecent() && createDecent(c, base, lines)) {
            return;
        }
        createBuiltin(c, base, lines);
    }

    private void createBuiltin(Crate c, Location top, List<String> lines) {
        List<UUID> ids = new ArrayList<>();
        double y = 0;
        for (String line : lines) {
            Location l = top.clone().subtract(0, y, 0);
            final String text = line;
            try {
                ArmorStand as = l.getWorld().spawn(l, ArmorStand.class, a -> {
                    a.setVisible(false);
                    a.setGravity(false);
                    a.setMarker(true);
                    a.setInvulnerable(true);
                    a.setCustomName(text);
                    a.setCustomNameVisible(true);
                    a.setPersistent(false);
                    a.setSilent(true);
                    a.setCollidable(false);
                });
                ids.add(as.getUniqueId());
            } catch (Exception ex) {
                plugin.getLogger().warning("No se pudo crear holograma: " + ex.getMessage());
                break;
            }
            y += 0.27;
        }
        stands.put(c.id, ids);
    }

    private boolean createDecent(Crate c, Location loc, List<String> lines) {
        try {
            Class<?> api = Class.forName("eu.decentsoftware.holograms.api.DHAPI");
            String name = "squackscrates_" + c.id;
            try {
                api.getMethod("removeHologram", String.class).invoke(null, name);
            } catch (Exception ignored) {
                // no existia
            }
            api.getMethod("createHologram", String.class, Location.class, List.class).invoke(null, name, loc, lines);
            decentNames.put(c.id, name);
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("DecentHolograms no respondio, se usan hologramas propios: " + t.getMessage());
            return false;
        }
    }

    public void remove(Crate c) {
        List<UUID> ids = stands.remove(c.id);
        if (ids != null) {
            for (UUID u : ids) {
                Entity e = Bukkit.getEntity(u);
                if (e != null) {
                    e.remove();
                }
            }
        }
        String dn = decentNames.remove(c.id);
        if (dn != null) {
            try {
                Class.forName("eu.decentsoftware.holograms.api.DHAPI").getMethod("removeHologram", String.class).invoke(null, dn);
            } catch (Throwable ignored) {
                // DecentHolograms ya no esta
            }
        }
    }

    public void removeAll() {
        for (Crate c : plugin.crates().all()) {
            remove(c);
        }
        for (String id : new ArrayList<>(stands.keySet())) {
            List<UUID> ids = stands.remove(id);
            if (ids != null) {
                for (UUID u : ids) {
                    Entity e = Bukkit.getEntity(u);
                    if (e != null) {
                        e.remove();
                    }
                }
            }
        }
    }

    // ---------------- action bar con las llaves del jugador ----------------

    private void actionBars() {
        double dist = plugin.cfg().get("config").getDouble("holograms.actionbar-distance", 4.0);
        double dist2 = dist * dist;
        for (Player p : Bukkit.getOnlinePlayers()) {
            for (Crate c : plugin.crates().all()) {
                if (c.location == null || c.location.getWorld() == null || !c.enabled) {
                    continue;
                }
                if (!c.location.getWorld().equals(p.getWorld())) {
                    continue;
                }
                if (c.location.clone().add(0.5, 0.5, 0.5).distanceSquared(p.getLocation()) <= dist2) {
                    int n = plugin.keys().count(p, c.keyId);
                    p.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                            net.md_5.bungee.api.chat.TextComponent.fromLegacyText(
                                    Text.color(Text.color(c.name) + " &8| ") + Msg.raw("keys-hologram", "%amount%", String.valueOf(n))));
                    break;
                }
            }
        }
    }
}
