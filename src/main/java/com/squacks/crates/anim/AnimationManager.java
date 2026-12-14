package com.squacks.crates.anim;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.fx.Fx;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.manager.SoundManager;
import com.squacks.crates.model.AnimationDef;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.ParticleSpec;
import com.squacks.crates.model.Rarity;
import com.squacks.crates.model.Reward;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Animaciones de apertura. El premio se decide con SecureRandom ANTES de empezar;
 * la animacion solo lo muestra. Si el jugador se desconecta o el servidor se apaga,
 * el premio se entrega igualmente.
 */
public class AnimationManager {

    private static final int REVEAL_TICKS = 60;
    private static final int[] RING = buildRing();

    /** Holder del inventario de animacion (los clics se cancelan siempre). */
    public static class Holder implements InventoryHolder {
        public Inventory inv;
        public int skipSlot = -1;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final SquackSCrates plugin;
    private final Map<String, AnimationDef> defs = new LinkedHashMap<>();
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Set<String> busy = new HashSet<>();
    private final NamespacedKey animKey;

    public AnimationManager(SquackSCrates plugin) {
        this.plugin = plugin;
        this.animKey = new NamespacedKey(plugin, "anim_item");
        load();
    }

    private static int[] buildRing() {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            l.add(i);
        }
        l.add(17);
        l.add(26);
        l.add(35);
        for (int i = 44; i >= 36; i--) {
            l.add(i);
        }
        l.add(27);
        l.add(18);
        l.add(9);
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = l.get(i);
        }
        return a;
    }

    // ---------------- definiciones ----------------

    public void load() {
        defs.clear();
        ConfigurationSection root = plugin.cfg().get("animations").getConfigurationSection("animations");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            AnimationDef d = new AnimationDef(id);
            d.type = s.getString("type", "ROULETTE").toUpperCase();
            d.duration = Math.max(20, Math.min(600, s.getInt("duration", 100)));
            d.speed = Math.max(0.25, Math.min(4.0, s.getDouble("speed", 1.0)));
            d.skippable = s.getBoolean("skippable", true);
            d.title = s.getString("title", d.title);
            d.subtitle = s.getString("subtitle", d.subtitle);
            d.revealTitle = s.getString("reveal-title", d.revealTitle);
            d.revealSubtitle = s.getString("reveal-subtitle", d.revealSubtitle);
            d.guiTitle = s.getString("gui-title", d.guiTitle);
            d.particles = ParticleSpec.load(s.getConfigurationSection("particles"), d.particles);
            defs.put(id, d);
        }
    }

    public void save(AnimationDef d) {
        FileConfiguration f = plugin.cfg().get("animations");
        String p = "animations." + d.id;
        f.set(p + ".type", d.type);
        f.set(p + ".duration", d.duration);
        f.set(p + ".speed", d.speed);
        f.set(p + ".skippable", d.skippable);
        f.set(p + ".title", d.title);
        f.set(p + ".subtitle", d.subtitle);
        f.set(p + ".reveal-title", d.revealTitle);
        f.set(p + ".reveal-subtitle", d.revealSubtitle);
        f.set(p + ".gui-title", d.guiTitle);
        d.particles.save(f.createSection(p + ".particles"));
        plugin.cfg().save("animations");
        defs.put(d.id, d);
    }

    public AnimationDef get(String id) {
        AnimationDef d = defs.get(id);
        if (d == null && !defs.isEmpty()) {
            d = defs.values().iterator().next();
        }
        return d;
    }

    public List<AnimationDef> all() {
        return new ArrayList<>(defs.values());
    }

    public NamespacedKey animKey() {
        return animKey;
    }

    // ---------------- sesiones ----------------

    public boolean isOpening(Player p) {
        return sessions.containsKey(p.getUniqueId());
    }

    public boolean isBusy(Crate c) {
        return busy.contains(c.id);
    }

    public void skip(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s != null && s.def.skippable && !s.finished && (p.hasPermission(plugin.cfg().get("permissions")
                .getString("skip-animation", "squackscrates.skipanimation")))) {
            s.finish(true);
            p.sendMessage(Msg.get("animation-skipped"));
        }
    }

    public boolean canSkip(Player p) {
        Session s = sessions.get(p.getUniqueId());
        return s != null && s.def.skippable && p.hasPermission(plugin.cfg().get("permissions")
                .getString("skip-animation", "squackscrates.skipanimation"));
    }

    /** Fin inmediato de la animacion de un jugador (desconexion). */
    public void quit(Player p) {
        Session s = sessions.get(p.getUniqueId());
        if (s != null) {
            s.finish(true);
        }
    }

    public void finishAll() {
        for (Session s : new ArrayList<>(sessions.values())) {
            s.finish(true);
        }
    }

    /**
     * Inicia una apertura real: la llave ya fue consumida.
     * @return false si no se pudo iniciar (el llamador debe devolver la llave)
     */
    public boolean start(Player p, Crate crate) {
        if (sessions.containsKey(p.getUniqueId())) {
            return false;
        }
        Reward win = plugin.rewards().pick(crate.id);
        if (win == null) {
            return false;
        }
        AnimationDef def = get(crate.animation);
        if (def == null) {
            giveReward(p, crate, win);
            return true;
        }
        busy.add(crate.id);
        try {
            Session s = new Session(p, crate, win, def, false);
            sessions.put(p.getUniqueId(), s);
            s.begin();
        } catch (Exception ex) {
            plugin.getLogger().severe("Error iniciando animacion, se entrega el premio directamente: " + ex);
            sessions.remove(p.getUniqueId());
            busy.remove(crate.id);
            giveReward(p, crate, win);
        }
        return true;
    }

    /** Prueba de una animacion desde el editor: no consume llaves ni entrega premios. */
    public void test(Player p, Crate crate, AnimationDef def) {
        if (sessions.containsKey(p.getUniqueId())) {
            return;
        }
        Reward win = plugin.rewards().pick(crate.id);
        if (win == null) {
            Msg.send(p, "crate-no-rewards");
            return;
        }
        Session s = new Session(p, crate, win, def, true);
        sessions.put(p.getUniqueId(), s);
        s.begin();
    }

    // ---------------- entrega del premio ----------------

    public void giveReward(Player p, Crate crate, Reward r) {
        try {
            if (r.giveItem && r.item != null) {
                Map<Integer, ItemStack> left = p.getInventory().addItem(r.item.clone());
                for (ItemStack o : left.values()) {
                    p.getWorld().dropItem(p.getLocation(), o);
                }
            }
            for (String cmd : r.commands) {
                try {
                    String c = cmd.startsWith("/") ? cmd.substring(1) : cmd;
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                            Text.replace(c, "%player%", p.getName(), "%crate%", crate.id, "%uuid%", p.getUniqueId().toString()));
                } catch (Exception ex) {
                    plugin.getLogger().warning("Comando de recompensa fallido '" + cmd + "': " + ex.getMessage());
                }
            }
            String name = Items.name(r.item) + (r.item != null && r.item.getAmount() > 1 ? " §7x" + r.item.getAmount() : "");
            if (r.message != null && !r.message.isEmpty()) {
                p.sendMessage(Msg.prefix() + Text.color(Text.replace(r.message, "%player%", p.getName(), "%reward%", name)));
            } else {
                p.sendMessage(Msg.get("reward-received", "%reward%", name, "%rarity%", r.rarity.colored()));
            }
            if (r.sound != null) {
                r.sound.play(p);
            }
            if (r.shouldBroadcast()) {
                Bukkit.broadcastMessage(Msg.get("reward-broadcast", "%player%", p.getName(), "%reward%", name,
                        "%crate%", Text.color(crate.name), "%rarity%", r.rarity.colored()));
            }
            plugin.data().statOpen(crate.id, r.rarity.name(), p.getUniqueId(), p.getName());
        } catch (Exception ex) {
            plugin.getLogger().severe("Error entregando recompensa: " + ex);
        }
    }

    private static Material paneFor(Rarity r) {
        String c;
        switch (r) {
            case UNCOMMON:
                c = "LIME";
                break;
            case RARE:
                c = "LIGHT_BLUE";
                break;
            case EPIC:
                c = "PURPLE";
                break;
            case LEGENDARY:
                c = "YELLOW";
                break;
            case MYTHIC:
                c = "RED";
                break;
            default:
                c = "LIGHT_GRAY";
                break;
        }
        return Material.valueOf(c + "_STAINED_GLASS_PANE");
    }

    private ItemStack icon(Reward r) {
        ItemStack it = Items.withLore(r.item, Arrays.asList("", "§7Rareza: " + r.rarity.colored()));
        it.setAmount(Math.max(1, Math.min(64, r.item.getAmount())));
        return it;
    }

    // =========================================================
    //  SESION
    // =========================================================
    private final class Session implements Runnable {
        final Player p;
        final Crate crate;
        final Reward win;
        final AnimationDef def;
        final boolean dry;
        final Location center;
        BukkitTask task;
        int t = 0;
        int phase = 0;
        int revealT = 0;
        boolean finished = false;
        boolean revealed = false;
        Holder holder;
        BossBar bar;
        Item shown;

        // ruleta
        List<Reward> strip;
        int shift = 0;
        final int rouletteSteps = 30;
        // spinner
        Reward[] ring;
        int spinSteps;
        int cursor = 0;
        int cursorStep = 0;

        Session(Player p, Crate crate, Reward win, AnimationDef def, boolean dry) {
            this.p = p;
            this.crate = crate;
            this.win = win;
            this.def = def;
            this.dry = dry;
            if (crate.location != null && crate.location.getWorld() != null && !dry) {
                this.center = crate.location.clone().add(0.5, 0.5, 0.5);
            } else {
                Vector dir = p.getLocation().getDirection().setY(0);
                if (dir.lengthSquared() < 0.001) {
                    dir = new Vector(0, 0, 1);
                }
                this.center = p.getLocation().add(dir.normalize().multiply(3)).add(0, 0.5, 0);
            }
        }

        String ph(String s) {
            String name = Items.name(win.item) + (win.item.getAmount() > 1 ? " §7x" + win.item.getAmount() : "");
            return Text.color(Text.replace(s, "%crate%", Text.color(crate.name), "%reward%", name,
                    "%rarity%", win.rarity.colored(), "%player%", p.getName()));
        }

        void begin() {
            FileConfiguration cfg = plugin.cfg().get("config");
            plugin.sounds().play(p, crate, "key-use");
            plugin.sounds().play(p, crate, "open-start");
            if (cfg.getBoolean("effects.titles", true)) {
                p.sendTitle(ph(def.title), ph(def.subtitle), 5, 50, 10);
            }
            if (cfg.getBoolean("effects.bossbar", true)) {
                bar = Bukkit.createBossBar(Text.color(crate.name), BarColor.BLUE, BarStyle.SEGMENTED_10);
                bar.addPlayer(p);
                bar.setProgress(0);
            }
            String type = def.type;
            if ("ROULETTE".equals(type)) {
                setupRoulette();
            } else if ("SPINNER".equals(type)) {
                setupSpinner();
            }
            if (def.skippable && canSkip(p)) {
                p.sendMessage(Msg.get("skip-hint"));
            }
            task = Bukkit.getScheduler().runTaskTimer(plugin, this, 1L, 1L);
        }

        @Override
        public void run() {
            try {
                if (finished) {
                    return;
                }
                if (!p.isOnline()) {
                    finish(true);
                    return;
                }
                t++;
                if (phase == 0) {
                    double eff = t * def.speed;
                    double pr = Math.min(1.0, eff / def.duration);
                    if (bar != null) {
                        bar.setProgress(pr);
                    }
                    visual(eff, pr);
                    if (eff >= def.duration) {
                        startReveal();
                    }
                } else {
                    revealT++;
                    revealTick();
                    if (revealT >= REVEAL_TICKS) {
                        finish(false);
                    }
                }
            } catch (Exception ex) {
                plugin.getLogger().severe("Error en animacion: " + ex);
                ex.printStackTrace();
                finish(true);
            }
        }

        // ------------- ruleta -------------
        void setupRoulette() {
            strip = new ArrayList<>();
            for (int i = 0; i < rouletteSteps + 9; i++) {
                Reward r = plugin.rewards().sample(crate.id);
                strip.add(r == null ? win : r);
            }
            strip.set(rouletteSteps + 4, win);
            holder = new Holder();
            holder.inv = Bukkit.createInventory(holder, 27, Text.color(def.guiTitle.isEmpty() ? "&b&lSQUACKS &8» &fRuleta" : def.guiTitle));
            if (def.skippable && canSkip(p)) {
                holder.skipSlot = 26;
            }
            renderRoulette();
            p.openInventory(holder.inv);
        }

        void renderRoulette() {
            if (holder == null || holder.inv == null) {
                return;
            }
            Reward centerR = strip.get(Math.min(strip.size() - 1, shift + 4));
            ItemStack pane = Items.make(paneFor(centerR.rarity), " ");
            for (int i = 0; i < 27; i++) {
                holder.inv.setItem(i, pane);
            }
            for (int i = 0; i < 9; i++) {
                holder.inv.setItem(9 + i, icon(strip.get(shift + i)));
            }
            holder.inv.setItem(4, Items.make(Material.HOPPER, "&e&l▼"));
            holder.inv.setItem(22, Items.make(Material.END_ROD, "&e&l▲"));
            holder.inv.setItem(18, Items.make(Material.NETHER_STAR, "&b&lSQUACKS STUDIO"));
            if (holder.skipSlot >= 0) {
                holder.inv.setItem(holder.skipSlot, Items.make(Material.BARRIER, "&c&lSaltar animación"));
            }
        }

        void tickRoulette(double eff) {
            boolean moved = false;
            while (shift < rouletteSteps && def.duration * Math.pow((shift + 1.0) / rouletteSteps, 2) <= eff) {
                shift++;
                moved = true;
            }
            if (moved) {
                renderRoulette();
                SoundManager sm = plugin.sounds();
                if (sm.enabled()) {
                    var spec = plugin.crates().sound(crate, "roulette-tick");
                    if (spec != null) {
                        p.playSound(p.getLocation(), com.squacks.crates.model.SoundSpec.norm(spec.key),
                                spec.volume, (float) (0.7 + 1.3 * shift / rouletteSteps));
                    }
                }
            }
        }

        // ------------- selector giratorio -------------
        void setupSpinner() {
            ring = new Reward[RING.length];
            for (int i = 0; i < RING.length; i++) {
                Reward r = plugin.rewards().sample(crate.id);
                ring[i] = r == null ? win : r;
            }
            int target = ThreadLocalRandom.current().nextInt(RING.length);
            ring[target] = win;
            spinSteps = RING.length * 3 + target;
            holder = new Holder();
            holder.inv = Bukkit.createInventory(holder, 45, Text.color(def.guiTitle.isEmpty() ? "&b&lSQUACKS &8» &fSelección" : def.guiTitle));
            if (def.skippable && canSkip(p)) {
                holder.skipSlot = 34;
            }
            renderSpinner();
            p.openInventory(holder.inv);
        }

        void renderSpinner() {
            if (holder == null || holder.inv == null) {
                return;
            }
            Reward cur = ring[cursor];
            ItemStack pane = Items.make(paneFor(cur.rarity), " ");
            for (int i = 0; i < 45; i++) {
                holder.inv.setItem(i, pane);
            }
            for (int i = 0; i < RING.length; i++) {
                ItemStack it = icon(ring[i]);
                if (i == cursor) {
                    it = Items.glow(it);
                }
                holder.inv.setItem(RING[i], it);
            }
            holder.inv.setItem(22, Items.glow(icon(cur)));
            if (holder.skipSlot >= 0) {
                holder.inv.setItem(holder.skipSlot, Items.make(Material.BARRIER, "&c&lSaltar animación"));
            }
        }

        void tickSpinner(double eff) {
            boolean moved = false;
            while (cursorStep < spinSteps && def.duration * Math.pow((cursorStep + 1.0) / spinSteps, 2) <= eff) {
                cursorStep++;
                moved = true;
            }
            if (moved) {
                cursor = cursorStep % RING.length;
                renderSpinner();
                var spec = plugin.crates().sound(crate, "select");
                if (plugin.sounds().enabled() && spec != null) {
                    p.playSound(p.getLocation(), com.squacks.crates.model.SoundSpec.norm(spec.key),
                            spec.volume * 0.7f, (float) (0.8 + 1.0 * cursorStep / spinSteps));
                }
            }
        }

        // ------------- visuales en el mundo -------------
        void visual(double eff, double pr) {
            ParticleSpec ps = def.particles;
            String part = ps.type;
            String col = ps.color;
            double rot = eff * 0.15;
            int tick = t;
            switch (def.type) {
                case "ROULETTE":
                    tickRoulette(eff);
                    Fx.draw(ps, center.clone().add(0, -0.3, 0), tick);
                    break;
                case "SPINNER":
                    tickSpinner(eff);
                    Fx.draw(ps, center.clone().add(0, -0.3, 0), tick);
                    break;
                case "ENERGY": {
                    for (int k = 0; k < 3; k++) {
                        double a = eff * 0.35 + k * 2 * Math.PI / 3;
                        double r = 3.0 * (1 - pr) + 0.3;
                        double y = 0.2 + (1 - pr) * 2.2;
                        Fx.spawn(center.clone().add(Math.cos(a) * r, y, Math.sin(a) * r), part, 2, 0.05, 0.0, col);
                        Fx.spawn(center.clone().add(Math.cos(a + 1) * r, y * 0.5, Math.sin(a + 1) * r), "ENCHANT", 3, 0.1, 0.0, col);
                    }
                    Fx.sphere(center, 0.4 + pr * 0.9, 14, rot, "END_ROD", col);
                    Fx.draw(ps, center.clone().add(0, -0.3, 0), tick);
                    if (t % 10 == 0) {
                        playPitch("block.beacon.ambient", 0.8f, (float) (0.6 + pr * 1.4));
                    }
                    break;
                }
                case "ASCEND": {
                    for (int k = 0; k < 6; k++) {
                        double a = k * Math.PI / 3 + rot * 0.5;
                        double y = ((eff * 0.04 + k / 6.0) % 1.0) * (2 + pr * 5);
                        Fx.spawn(center.clone().add(Math.cos(a) * 1.5, y - 0.3, Math.sin(a) * 1.5), part, 3, 0.05, 0.01, col);
                    }
                    Fx.helix(center.clone().add(0, -0.3, 0), 0.9, 1 + pr * 5, 26, rot, "END_ROD", col);
                    Fx.draw(ps, center.clone().add(0, -0.3, 0), tick);
                    if (t % 8 == 0) {
                        playPitch("entity.firework_rocket.launch", 0.4f, (float) (0.8 + pr));
                    }
                    break;
                }
                case "BEAMS": {
                    int n = 3 + (int) (pr * 5);
                    double h = 12 * Math.min(1.0, pr * 2.2);
                    for (int k = 0; k < n; k++) {
                        double a = rot + k * 2 * Math.PI / n;
                        Fx.beam(center.clone().add(Math.cos(a) * 2.2, -0.4, Math.sin(a) * 2.2), h, 0.6, part, col);
                    }
                    Fx.circle(center.clone().add(0, -0.3, 0), 2.2, 28, rot, "GLOW", col);
                    if (t % 10 == 0) {
                        playPitch("block.beacon.ambient", 0.8f, (float) (0.7 + pr));
                    }
                    break;
                }
                case "EXPLOSION": {
                    if (pr < 0.7) {
                        double r = 3.0 * (1 - pr / 0.7) + 0.3;
                        Fx.sphere(center, r, 36, rot * 2, part, col);
                        if (t % 6 == 0) {
                            playPitch("block.note_block.bass", 0.9f, (float) (0.5 + pr * 1.5));
                        }
                    } else if (t % 4 == 0) {
                        ThreadLocalRandom rnd = ThreadLocalRandom.current();
                        Location at = center.clone().add(rnd.nextDouble(-1.5, 1.5), rnd.nextDouble(0, 1.5), rnd.nextDouble(-1.5, 1.5));
                        Fx.burst(at, 30, 0.35, part, col);
                        Fx.spawn(at, "EXPLOSION", 1, 0, 0);
                        Fx.spawn(at, "LAVA", 6, 0.4, 0.0, col);
                        playPitch("entity.generic.explode", 0.5f, (float) (0.8 + rnd.nextDouble(0.5)));
                    }
                    break;
                }
                case "SHOWCASE": {
                    Fx.draw(ps, center.clone().add(0, -0.3, 0), tick);
                    Fx.helix(center.clone().add(0, -0.3, 0), 0.8, 2.5 * pr + 0.5, 24, rot, "GLOW", col);
                    if (t % 8 == 0) {
                        playPitch("block.amethyst_block.chime", 0.8f, (float) (0.8 + pr));
                    }
                    break;
                }
                case "MYTHIC": {
                    Fx.draw(ps, center.clone().add(0, -0.3, 0), tick);
                    int n = 4 + (int) (pr * 6);
                    for (int k = 0; k < n; k++) {
                        double a = -rot + k * 2 * Math.PI / n;
                        Fx.beam(center.clone().add(Math.cos(a) * 3, -0.4, Math.sin(a) * 3), 14 * Math.min(1.0, pr * 2), 0.7, "SOUL_FIRE_FLAME", col);
                    }
                    Fx.helix(center.clone().add(0, -0.3, 0), 1.2, 3 + pr * 3, 30, rot * 2, "DRAGON_BREATH", col);
                    Fx.sphere(center, 1.5 + Math.sin(eff * 0.2) * 0.4, 24, rot, "PORTAL", col);
                    if (t == 1) {
                        playPitch("entity.wither.spawn", 0.6f, 1.2f);
                    }
                    if (t % 30 == 0 && plugin.cfg().get("config").getBoolean("effects.lightning", true)) {
                        center.getWorld().strikeLightningEffect(center.clone().add(
                                ThreadLocalRandom.current().nextDouble(-3, 3), -1, ThreadLocalRandom.current().nextDouble(-3, 3)));
                    }
                    if (t % 10 == 0) {
                        playPitch("entity.ender_dragon.flap", 0.6f, (float) (0.6 + pr));
                    }
                    break;
                }
                default:
                    Fx.draw(ps, center, tick);
                    break;
            }
        }

        void playPitch(String key, float vol, float pitch) {
            if (!plugin.sounds().enabled()) {
                return;
            }
            try {
                center.getWorld().playSound(center, key, vol, pitch);
            } catch (Throwable ignored) {
                // sonido no disponible
            }
        }

        // ------------- revelacion -------------
        void startReveal() {
            phase = 1;
            revealed = true;
            if (holder != null && holder.inv != null) {
                if ("ROULETTE".equals(def.type)) {
                    shift = rouletteSteps;
                    renderRoulette();
                } else if ("SPINNER".equals(def.type)) {
                    cursor = Math.floorMod(spinSteps, RING.length);
                    renderSpinner();
                }
                holder.skipSlot = -1;
            }
            plugin.sounds().play(p, crate, "select");
            plugin.sounds().play(p, crate, SoundManager.rewardAction(win.rarity));
            try {
                p.playSound(p.getLocation(), com.squacks.crates.model.SoundSpec.norm(win.rarity.sound()), 1.0f, 1.0f);
            } catch (Throwable ignored) {
                // sonido de rareza invalido
            }
            if (plugin.cfg().get("config").getBoolean("effects.titles", true)) {
                p.sendTitle(ph(def.revealTitle), ph(def.revealSubtitle), 5, 50, 15);
            }
            if (crate.rarityEffects) {
                plugin.effects().celebrate(p, center.clone().add(0, 0.8, 0), win.rarity, true);
            }
            try {
                ItemStack disp = win.item.clone();
                disp.setAmount(1);
                Location at = center.clone().add(0, 1.3, 0);
                shown = at.getWorld().dropItem(at, disp);
                shown.setPickupDelay(32767);
                shown.setGravity(false);
                shown.setVelocity(new Vector(0, 0, 0));
                shown.setInvulnerable(true);
                shown.setPersistent(false);
                shown.setCustomName(Items.name(win.item) + (win.item.getAmount() > 1 ? " §7x" + win.item.getAmount() : ""));
                shown.setCustomNameVisible(true);
                shown.getPersistentDataContainer().set(animKey, PersistentDataType.BYTE, (byte) 1);
            } catch (Exception ex) {
                shown = null;
            }
        }

        void revealTick() {
            if (shown != null && shown.isValid()) {
                shown.setPickupDelay(32767);
                shown.setVelocity(new Vector(0, 0, 0));
                shown.teleport(center.clone().add(0, 1.3 + 0.12 * Math.sin(revealT * 0.25), 0));
            }
            if (crate.rarityEffects) {
                String hex = win.rarity.hex();
                Fx.circle(center.clone().add(0, 0.3 + (revealT % 20) * 0.08, 0), 1.1, 16, revealT * 0.2, win.rarity.particle(), hex);
                if (win.rarity.ordinal() >= 4) {
                    Fx.helix(center.clone().add(0, -0.2, 0), 0.8, 3, 22, revealT * 0.25, "END_ROD", hex);
                }
            }
        }

        // ------------- fin -------------
        void finish(boolean quick) {
            if (finished) {
                return;
            }
            finished = true;
            try {
                if (task != null) {
                    task.cancel();
                }
                if (!dry) {
                    giveReward(p, crate, win);
                } else if (p.isOnline()) {
                    Msg.plain(p, "&7(Prueba) El premio habria sido: " + Items.name(win.item));
                }
                if (quick && p.isOnline() && !revealed && crate.rarityEffects) {
                    plugin.effects().celebrate(p, center.clone().add(0, 0.8, 0), win.rarity, false);
                }
            } catch (Exception ex) {
                plugin.getLogger().severe("Error al finalizar animacion: " + ex);
            } finally {
                try {
                    if (shown != null) {
                        shown.remove();
                    }
                    if (bar != null) {
                        bar.removeAll();
                    }
                    if (p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() instanceof Holder) {
                        p.closeInventory();
                    }
                } catch (Exception ignored) {
                    // limpieza best-effort
                }
                sessions.remove(p.getUniqueId());
                busy.remove(crate.id);
            }
        }
    }
}
