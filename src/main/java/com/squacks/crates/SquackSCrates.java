package com.squacks.crates;

import com.squacks.crates.anim.AnimationManager;
import com.squacks.crates.cmd.SqCommand;
import com.squacks.crates.fx.EffectManager;
import com.squacks.crates.gui.GuiManager;
import com.squacks.crates.gui.Prompts;
import com.squacks.crates.listener.CrateListener;
import com.squacks.crates.listener.MenuListener;
import com.squacks.crates.listener.PlayerListener;
import com.squacks.crates.manager.Cfg;
import com.squacks.crates.manager.CrateManager;
import com.squacks.crates.manager.DataManager;
import com.squacks.crates.manager.HologramManager;
import com.squacks.crates.manager.KeyAllManager;
import com.squacks.crates.manager.KeyManager;
import com.squacks.crates.manager.RewardManager;
import com.squacks.crates.manager.SoundManager;
import com.squacks.crates.net.RedisBridge;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** SquackSCrates - SquackS Studio. Sistema profesional de crates, llaves y recompensas. */
public class SquackSCrates extends JavaPlugin {

    private static SquackSCrates instance;

    private Cfg cfg;
    private DataManager data;
    private SoundManager sounds;
    private KeyManager keys;
    private CrateManager crates;
    private RewardManager rewards;
    private EffectManager effects;
    private HologramManager holograms;
    private AnimationManager anims;
    private KeyAllManager keyAll;
    private GuiManager gui;
    private Prompts prompts;
    private RedisBridge net;
    private BukkitTask saveTask;

    public static SquackSCrates get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        try {
            cfg = new Cfg(this);
            data = new DataManager(this);
            sounds = new SoundManager(this);
            keys = new KeyManager(this);
            crates = new CrateManager(this);
            rewards = new RewardManager(this);
            effects = new EffectManager(this);
            holograms = new HologramManager(this);
            anims = new AnimationManager(this);
            keyAll = new KeyAllManager(this);
            gui = new GuiManager(this);
            prompts = new Prompts(this);
        } catch (Throwable t) {
            getLogger().severe("No se pudo iniciar SquackSCrates: " + t);
            t.printStackTrace();
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        SqCommand cmd = new SqCommand(this);
        PluginCommand pc = getCommand("sq");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }
        Bukkit.getPluginManager().registerEvents(new CrateListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MenuListener(this), this);
        Bukkit.getPluginManager().registerEvents(new PlayerListener(this), this);
        Bukkit.getPluginManager().registerEvents(prompts, this);

        effects.start();
        holograms.start();
        restartNetwork();

        // Guardado periodico de data.yml (cada 30 s, solo si hay cambios)
        saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> data.flush(), 600L, 600L);

        getLogger().info("SquackSCrates " + getDescription().getVersion() + " activado - SQUACKS STUDIO - "
                + crates.all().size() + " crates, " + keys.all().size() + " llaves.");
    }

    @Override
    public void onDisable() {
        if (anims != null) {
            anims.finishAll();
        }
        if (keyAll != null) {
            keyAll.stop();
        }
        if (effects != null) {
            effects.stop();
        }
        if (holograms != null) {
            holograms.stop();
        }
        if (net != null) {
            net.stop();
        }
        if (saveTask != null) {
            saveTask.cancel();
        }
        if (data != null) {
            data.flush();
        }
        instance = null;
    }

    /** (Re)inicia la conexion Redis segun config.yml. */
    public void restartNetwork() {
        if (net != null) {
            net.stop();
            net = null;
        }
        FileConfiguration c = cfg.get("config");
        if (!c.getBoolean("network.enabled", false)) {
            return;
        }
        net = new RedisBridge(this,
                c.getString("network.redis.host", "127.0.0.1"),
                c.getInt("network.redis.port", 6379),
                c.getString("network.redis.password", ""),
                c.getString("network.redis.channel", "squackscrates:keyall"),
                msg -> keyAll.onNetwork(msg));
        net.start();
    }

    /** Recarga todo sin reiniciar el servidor. */
    public void reloadAll() {
        anims.finishAll();
        cfg.reloadAll();
        Fx_setBudget();
        keys.load();
        crates.load();
        rewards.clearCache();
        anims.load();
        keyAll.reload();
        holograms.refreshAll();
        restartNetwork();
        gui.refreshOpen();
    }

    private void Fx_setBudget() {
        com.squacks.crates.fx.Fx.setMaxBudget(cfg.get("config").getInt("limits.max-particles-per-tick", 1800));
    }

    public Cfg cfg() {
        return cfg;
    }

    public DataManager data() {
        return data;
    }

    public SoundManager sounds() {
        return sounds;
    }

    public KeyManager keys() {
        return keys;
    }

    public CrateManager crates() {
        return crates;
    }

    public RewardManager rewards() {
        return rewards;
    }

    public EffectManager effects() {
        return effects;
    }

    public HologramManager holograms() {
        return holograms;
    }

    public AnimationManager anims() {
        return anims;
    }

    public KeyAllManager keyAll() {
        return keyAll;
    }

    public GuiManager gui() {
        return gui;
    }

    public Prompts prompts() {
        return prompts;
    }

    public RedisBridge net() {
        return net;
    }
}
