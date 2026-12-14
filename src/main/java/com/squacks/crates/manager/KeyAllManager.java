package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/** KeyAll local, global (Redis) y personal, con cuenta regresiva, historial y control anti-duplicados. */
public class KeyAllManager {

    private final SquackSCrates plugin;
    private BukkitTask countdownTask;
    private BukkitTask scheduleTask;
    private volatile boolean running = false;

    public KeyAllManager(SquackSCrates plugin) {
        this.plugin = plugin;
        startSchedule();
    }

    private FileConfiguration cfg() {
        return plugin.cfg().get("keyall");
    }

    // ---------------- valores configurables ----------------

    public boolean enabled() {
        return cfg().getBoolean("keyall.enabled", true);
    }

    public String crateId() {
        return cfg().getString("keyall.crate", "");
    }

    public int amount() {
        return Math.max(1, cfg().getInt("keyall.amount", 1));
    }

    public boolean announcement() {
        return cfg().getBoolean("keyall.announcement", true);
    }

    public boolean sound() {
        return cfg().getBoolean("keyall.sound", true);
    }

    public int countdown() {
        return Math.max(0, cfg().getInt("keyall.countdown", 0));
    }

    public String inventoryFull() {
        return cfg().getString("keyall.delivery.inventory-full", "pending");
    }

    public boolean scheduleEnabled() {
        return cfg().getBoolean("keyall.schedule.enabled", false);
    }

    public int scheduleMinutes() {
        return Math.max(1, cfg().getInt("keyall.schedule.interval-minutes", 60));
    }

    public boolean scheduleGlobal() {
        return cfg().getBoolean("keyall.schedule.global", false);
    }

    public void set(String path, Object value) {
        cfg().set("keyall." + path, value);
        plugin.cfg().save("keyall");
        if (path.startsWith("schedule")) {
            startSchedule();
        }
    }

    public void reload() {
        plugin.cfg().reloadAll();
        startSchedule();
    }

    public boolean isRunning() {
        return running;
    }

    // ---------------- programacion ----------------

    public void startSchedule() {
        if (scheduleTask != null) {
            scheduleTask.cancel();
            scheduleTask = null;
        }
        if (!scheduleEnabled()) {
            return;
        }
        long period = scheduleMinutes() * 60L * 20L;
        scheduleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (enabled() && !running) {
                if (scheduleGlobal()) {
                    runGlobal(Bukkit.getConsoleSender());
                } else {
                    runLocal(Bukkit.getConsoleSender());
                }
            }
        }, period, period);
    }

    public void stop() {
        if (countdownTask != null) {
            countdownTask.cancel();
        }
        if (scheduleTask != null) {
            scheduleTask.cancel();
        }
        running = false;
    }

    // ---------------- ejecucion ----------------

    private boolean validate(CommandSender by) {
        if (!enabled()) {
            Msg.send(by, "keyall-disabled");
            return false;
        }
        Crate c = plugin.crates().get(crateId());
        if (c == null) {
            Msg.send(by, "unknown-crate", "%crate%", crateId());
            return false;
        }
        if (plugin.keys().get(c.keyId) == null) {
            Msg.plain(by, "&cLa crate " + c.id + " usa la llave '" + c.keyId + "' que no existe.");
            return false;
        }
        if (running) {
            Msg.send(by, "keyall-running");
            return false;
        }
        return true;
    }

    /** /sq keyall : solo este servidor. */
    public void runLocal(CommandSender by) {
        if (!validate(by)) {
            return;
        }
        String id = UUID.randomUUID().toString();
        plugin.data().markEvent(id);
        execute(id, crateId(), amount(), by.getName(), announcement(), "LOCAL");
    }

    /** /sq keyall global : toda la network via Redis. */
    public void runGlobal(CommandSender by) {
        if (!validate(by)) {
            return;
        }
        String id = UUID.randomUUID().toString();
        plugin.data().markEvent(id);
        String crate = crateId();
        int amt = amount();
        boolean ann = announcement();
        if (plugin.net() != null && plugin.net().isConnected()) {
            String server = plugin.cfg().get("config").getString("network.server-name", "server");
            String payload = String.join("|", "keyall", id, server, crate, String.valueOf(amt), ann ? "1" : "0", by.getName());
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                boolean ok = plugin.net().publish(payload);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (ok) {
                        Msg.send(by, "keyall-global-sent");
                    } else {
                        Msg.send(by, "keyall-global-fallback");
                    }
                });
            });
            execute(id, crate, amt, by.getName(), ann, "GLOBAL");
        } else {
            Msg.send(by, "keyall-global-fallback");
            execute(id, crate, amt, by.getName(), ann, "LOCAL");
        }
    }

    /** /sq keyall personal <jugador>. */
    public void runPersonal(CommandSender by, Player target) {
        if (!enabled()) {
            Msg.send(by, "keyall-disabled");
            return;
        }
        Crate c = plugin.crates().get(crateId());
        if (c == null) {
            Msg.send(by, "unknown-crate", "%crate%", crateId());
            return;
        }
        giveTo(target, c, amount());
        plugin.data().addHistory(stamp() + " | PERSONAL | " + c.id + " x" + amount() + " | " + target.getName() + " | por " + by.getName());
        Msg.send(by, "keyall-personal", "%player%", target.getName());
    }

    /** Mensaje recibido desde Redis (hilo de red). */
    public void onNetwork(String raw) {
        String[] p = raw.split("\\|", -1);
        if (p.length < 7 || !"keyall".equals(p[0])) {
            return;
        }
        String id = p[1];
        String origin = p[2];
        String crate = p[3];
        int amt;
        try {
            amt = Integer.parseInt(p[4]);
        } catch (NumberFormatException ex) {
            return;
        }
        boolean ann = "1".equals(p[5]);
        String by = p[6];
        String me = plugin.cfg().get("config").getString("network.server-name", "server");
        if (origin.equals(me)) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.data().eventSeen(id)) {
                return;
            }
            plugin.data().markEvent(id);
            if (plugin.crates().get(crate) == null || amt <= 0) {
                plugin.getLogger().warning("KeyAll de la red ignorado: crate '" + crate + "' no existe aqui.");
                return;
            }
            if (!enabled()) {
                return;
            }
            execute(id, crate, amt, by + "@" + origin, ann, "RED");
        });
    }

    private void execute(String eventId, String crateId, int amount, String by, boolean announce, String scope) {
        Crate c = plugin.crates().get(crateId);
        if (c == null) {
            return;
        }
        int secs = countdown();
        running = true;
        if (secs <= 0) {
            deliver(eventId, c, amount, by, announce, scope);
            return;
        }
        final int[] left = {secs};
        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (left[0] <= 0) {
                if (countdownTask != null) {
                    countdownTask.cancel();
                }
                deliver(eventId, c, amount, by, announce, scope);
                return;
            }
            if (announce) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendMessage(Msg.get("keyall-countdown", "%seconds%", String.valueOf(left[0])));
                    p.sendTitle(Msg.raw("keyall-countdown-title"),
                            Msg.raw("keyall-countdown-subtitle", "%seconds%", String.valueOf(left[0])), 0, 25, 5);
                    plugin.sounds().play(p, "countdown");
                }
            }
            left[0]--;
        }, 0L, 20L);
    }

    private void deliver(String eventId, Crate c, int amount, String by, boolean announce, String scope) {
        try {
            if (announce) {
                String ann = cfg().getString("keyall.messages.announcement", "&b&lSQUACKS &8» &f¡KEYALL ACTIVADO!");
                String text = Text.color(Text.replace(ann, "%amount%", String.valueOf(amount), "%crate%", Text.color(c.name)));
                Bukkit.broadcastMessage(text);
            }
            int count = 0;
            for (Player p : new ArrayList<>(Bukkit.getOnlinePlayers())) {
                if (plugin.data().delivered(eventId, p.getUniqueId())) {
                    continue;
                }
                plugin.data().markDelivered(eventId, p.getUniqueId());
                giveTo(p, c, amount);
                count++;
            }
            plugin.data().addHistory(stamp() + " | " + scope + " | " + c.id + " x" + amount + " | " + count + " jugadores | por " + by);
            Bukkit.getConsoleSender().sendMessage(Msg.get("keyall-done", "%players%", String.valueOf(count)));
        } finally {
            running = false;
        }
    }

    private void giveTo(Player p, Crate c, int amount) {
        plugin.keys().give(p, c.keyId, amount, false, inventoryFull());
        String rec = cfg().getString("keyall.messages.received", "&b&lSQUACKS &8» &fHas recibido &b%amount% &fllaves.");
        p.sendMessage(Text.color(Text.replace(rec, "%amount%", String.valueOf(amount), "%crate%", Text.color(c.name))));
        if (sound()) {
            plugin.sounds().play(p, "keyall");
        }
    }

    private String stamp() {
        return new SimpleDateFormat("dd/MM HH:mm").format(new Date());
    }

    public List<String> history() {
        return plugin.data().history();
    }
}
