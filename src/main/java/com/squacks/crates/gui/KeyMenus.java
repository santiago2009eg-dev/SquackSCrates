package com.squacks.crates.gui;

import com.squacks.crates.fx.Fx;
import com.squacks.crates.manager.KeyAllManager;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.KeyDef;
import com.squacks.crates.model.SoundSpec;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Selectores reutilizables de sonido y particula. */
final class Pickers {

    private Pickers() {
    }

    static void sound(GuiManager g, Player p, Consumer<String> pick, Runnable back) {
        List<GuiManager.Choice> l = new ArrayList<>();
        l.add(new GuiManager.Choice("__custom__", Items.glow(Items.make(Material.WRITABLE_BOOK, "&e&lEscribir otro sonido",
                "&7Escribe la clave de Minecraft", "&7(ej: entity.player.levelup)"))));
        for (String s : g.plugin.sounds().available()) {
            l.add(new GuiManager.Choice(s, Items.make(Material.NOTE_BLOCK, "&b" + s, "&eClic para elegir (se reproduce)")));
        }
        g.openChoice(p, "&b&lSQUACKS &8» &fElegir sonido", l, v -> {
            if (v.equals("__custom__")) {
                g.askText(p, "Escribe la clave del sonido (ej: block.beacon.activate):", s -> {
                    new SoundSpec(s, 1f, 1f).play(p);
                    pick.accept(s.trim());
                }, back);
            } else {
                new SoundSpec(v, 1f, 1f).play(p);
                pick.accept(v);
            }
        }, back);
    }

    static boolean supported(Particle part) {
        try {
            Class<?> dt = part.getDataType();
            return dt == null || dt == Void.class || dt == Particle.DustOptions.class || dt == Particle.DustTransition.class
                    || dt == org.bukkit.inventory.ItemStack.class || dt == org.bukkit.block.data.BlockData.class
                    || dt == org.bukkit.Color.class || dt == Float.class || dt == Integer.class;
        } catch (Throwable t) {
            return false;
        }
    }

    static void particle(GuiManager g, Player p, Consumer<String> pick, Runnable back) {
        Set<String> names = new LinkedHashSet<>(g.plugin.cfg().get("config").getStringList("particle-favorites"));
        try {
            for (Particle part : Particle.values()) {
                if (supported(part)) {
                    names.add(part.name());
                }
            }
        } catch (Throwable ignored) {
            // la lista de favoritas basta
        }
        List<GuiManager.Choice> l = new ArrayList<>();
        l.add(new GuiManager.Choice("__custom__", Items.glow(Items.make(Material.WRITABLE_BOOK, "&e&lEscribir otra partícula",
                "&7Escribe el nombre exacto (ej: END_ROD)"))));
        for (String n : names) {
            if (Fx.particle(n) != null) {
                l.add(new GuiManager.Choice(n, Items.make(Material.FIREWORK_STAR, "&b" + n, "&eClic para elegir")));
            }
        }
        g.openChoice(p, "&b&lSQUACKS &8» &fElegir partícula", l, v -> {
            if (v.equals("__custom__")) {
                g.askText(p, "Escribe el nombre de la partícula:", s -> {
                    if (Fx.particle(s) == null) {
                        Msg.send(p, "gui-invalid-value");
                        back.run();
                        return;
                    }
                    pick.accept(s.trim().toUpperCase());
                }, back);
            } else {
                pick.accept(v);
            }
        }, back);
    }
}

/** Menu de llaves. */
final class KeysMenu extends Menu {

    private final GuiManager g;
    private int page;

    KeysMenu(GuiManager g, Player p, int page) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fLlaves", 6);
        this.g = g;
        this.page = page;
    }

    @Override
    protected void build() {
        List<KeyDef> all = plugin.keys().all();
        int per = 45;
        int pages = Math.max(1, (all.size() + per - 1) / per);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < per; i++) {
            int idx = page * per + i;
            if (idx >= all.size()) {
                break;
            }
            KeyDef k = all.get(idx);
            Crate c = plugin.keys().crateOf(k.id);
            set(i, Items.make(k.material, 1, k.name, GuiManager.lore("&7ID: &f" + k.id, "&7Crate: " + (c == null ? "&cninguna" : Text.color(c.name)),
                    "&7Material: &f" + k.material.name(), "", "&eClic para editar"), k.glow), e -> g.openKeyEdit(viewer, k));
        }
        for (int i = 45; i < 54; i++) {
            set(i, Items.make(Material.BLUE_STAINED_GLASS_PANE, " "));
        }
        if (page > 0) {
            set(45, Items.make(Material.ARROW, "&e« Anterior"), e -> {
                page--;
                redraw();
            });
        }
        set(47, Items.make(Material.BARRIER, "&cVolver"), e -> g.openMain(viewer));
        set(49, Items.make(Material.LIME_DYE, "&a&lCrear llave", "&7Escribe el ID de la nueva llave."), e ->
                g.askText(viewer, "Escribe el ID de la nueva llave:", s -> {
                    String id = s.toLowerCase();
                    if (!Text.validId(id) || plugin.keys().get(id) != null) {
                        Msg.send(viewer, "invalid-id");
                        g.openKeys(viewer);
                        return;
                    }
                    KeyDef k = plugin.keys().create(id);
                    k.lore = new ArrayList<>(Arrays.asList("&7Abre la crate %crate%", "", "&fHaz clic derecho sobre la crate", "&8SQUACKS STUDIO"));
                    plugin.keys().save(k);
                    g.openKeyEdit(viewer, k);
                }, () -> g.openKeys(viewer)));
        set(51, Items.make(Material.SPYGLASS, "&b&lConsultar llaves", "&7Consulta las llaves de un jugador.", "", "&eClic para consultar"), e ->
                g.askText(viewer, "Escribe el nombre del jugador conectado:", s -> {
                    Player t = Bukkit.getPlayerExact(s);
                    if (t == null) {
                        Msg.send(viewer, "unknown-player", "%player%", s);
                    } else {
                        viewer.sendMessage(Msg.get("keys-header", "%player%", t.getName()));
                        boolean any = false;
                        for (KeyDef k : plugin.keys().all()) {
                            int n = plugin.keys().count(t, k.id);
                            if (n > 0) {
                                any = true;
                                viewer.sendMessage(Msg.raw("keys-line", "%crate%", Text.color(k.name), "%amount%", String.valueOf(n)));
                            }
                        }
                        if (!any) {
                            viewer.sendMessage(Msg.raw("keys-none"));
                        }
                    }
                    g.openKeys(viewer);
                }, () -> g.openKeys(viewer)));
        set(53, Items.make(Material.ARROW, "&eSiguiente »"), e -> {
            page++;
            redraw();
        });
        if (page >= pages - 1) {
            set(53, Items.make(Material.BLUE_STAINED_GLASS_PANE, " "));
        }
    }
}

/** Editor de una llave. */
final class KeyEditMenu extends Menu {

    private final GuiManager g;
    private final KeyDef k;

    KeyEditMenu(GuiManager g, Player p, KeyDef k) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fLlave: &b" + k.id, 5);
        this.g = g;
        this.k = k;
    }

    private void again() {
        g.openKeyEdit(viewer, k);
    }

    private void saved() {
        plugin.keys().save(k);
        plugin.holograms().refreshAll();
        Msg.send(viewer, "gui-saved");
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        Crate c = plugin.keys().crateOf(k.id);
        List<String> lore = new ArrayList<>();
        for (String l : k.lore) {
            lore.add(l.replace("%crate%", c == null ? k.id : c.name));
        }
        set(4, Items.make(k.material, 1, k.name, lore, k.glow));
        set(10, Items.make(Material.NAME_TAG, "&b&lCambiar nombre", "&7Actual: &r" + k.name, "", "&eClic para editar"), e ->
                g.askText(viewer, "Escribe el nuevo nombre de la llave (HEX y degradados permitidos):", s -> {
                    k.name = s;
                    saved();
                    again();
                }, this::again));
        set(11, Items.make(k.material, "&b&lCambiar material", "&7Actual: &f" + k.material.name(), "", "&eClic para editar"), e ->
                g.askText(viewer, "Escribe el material de la llave (ej: TRIPWIRE_HOOK):", s -> {
                    Material m = Items.mat(s, null);
                    if (m == null) {
                        Msg.send(viewer, "gui-invalid-material");
                    } else {
                        k.material = m;
                        saved();
                    }
                    again();
                }, this::again));
        set(12, Items.make(Material.WRITABLE_BOOK, "&b&lModificar lore", "&7Separa lineas con | (usa %crate%).", "", "&eClic para editar"), e ->
                g.askText(viewer, "Escribe el lore (lineas separadas por |):", s -> {
                    k.lore = new ArrayList<>(Arrays.asList(s.split("\\|")));
                    saved();
                    again();
                }, this::again));
        set(13, Items.make(k.glow ? Material.ENCHANTED_BOOK : Material.BOOK, "&b&lEncantamiento visual: " + (k.glow ? "&aON" : "&cOFF"), "", "&eClic para alternar"), e -> {
            k.glow = !k.glow;
            saved();
            redraw();
        });
        set(14, Items.make(Material.CHEST, "&b&lAsociar con crate", "&7Actual: " + (c == null ? "&cninguna" : Text.color(c.name)), "", "&eClic para elegir crate"), e ->
                g.pickCrate(viewer, "&b&lSQUACKS &8» &fCrate que usa esta llave", cr -> {
                    cr.keyId = k.id;
                    plugin.crates().save(cr);
                    plugin.holograms().refresh(cr);
                    Msg.send(viewer, "gui-saved");
                    again();
                }));
        set(15, Items.make(Material.EMERALD, "&a&lEntregarme llaves", "&eClic para indicar la cantidad"), e ->
                g.askNumber(viewer, "Cantidad de llaves para ti (1-2304):", 1, 2304, v -> {
                    plugin.keys().give(viewer, k.id, (int) Math.round(v), true);
                    again();
                }, this::again));
        set(16, Items.make(Material.PLAYER_HEAD, "&a&lEntregar a un jugador", "&eClic para elegir jugador y cantidad"), e ->
                g.askText(viewer, "Escribe el nombre del jugador conectado:", name -> {
                    Player t = Bukkit.getPlayerExact(name);
                    if (t == null) {
                        Msg.send(viewer, "unknown-player", "%player%", name);
                        again();
                        return;
                    }
                    g.askNumber(viewer, "Cantidad de llaves (1-2304):", 1, 2304, v -> {
                        int amt = (int) Math.round(v);
                        plugin.keys().give(t, k.id, amt, true);
                        t.sendMessage(Msg.get("key-received", "%amount%", String.valueOf(amt), "%crate%", Text.color(k.name)));
                        Msg.send(viewer, "key-given", "%amount%", String.valueOf(amt), "%crate%", Text.color(k.name), "%player%", t.getName());
                        again();
                    }, this::again);
                }, this::again));
        set(19, Items.make(Material.TNT, "&c&lEliminar llave", "&7No se puede si una crate la usa.", "", "&eClic para eliminar"), e -> {
            if (c != null) {
                Msg.plain(viewer, "&cLa crate &f" + c.id + " &cusa esta llave. Asigna otra primero.");
                return;
            }
            g.openConfirm(viewer, "&c&lEliminar llave " + k.id, GuiManager.lore("&7Las llaves ya entregadas dejaran", "&7de funcionar."), () -> {
                plugin.keys().delete(k.id);
                g.openKeys(viewer);
            }, this::again);
        });
        set(36, Items.make(Material.BARRIER, "&cVolver"), e -> g.openKeys(viewer));
        brand(40);
    }
}

/** Panel KeyAll. */
final class KeyAllMenu extends Menu {

    private final GuiManager g;

    KeyAllMenu(GuiManager g, Player p) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fSistema KeyAll", 5);
        this.g = g;
    }

    private void again() {
        g.openKeyAll(viewer);
    }

    @Override
    protected void build() {
        KeyAllManager ka = plugin.keyAll();
        border(Material.BLUE_STAINED_GLASS_PANE);
        Crate c = plugin.crates().get(ka.crateId());
        List<String> info = new ArrayList<>();
        info.add("&7Crate: " + (c == null ? "&c" + ka.crateId() + " (no existe)" : Text.color(c.name)));
        info.add("&7Cantidad: &f" + ka.amount());
        info.add("&7Tipo de entrega: &fLocal / Global / Personal");
        info.add("&7Estado: " + (ka.enabled() ? (ka.isRunning() ? "&eEn cuenta regresiva" : "&aActivo") : "&cDesactivado"));
        info.add("&7Red: " + (plugin.net() != null && plugin.net().isConnected() ? "&aConectada" : "&cNo conectada"));
        info.add("&7Última entrega: &f" + plugin.data().lastKeyAll());
        info.add("");
        info.add("&7Historial:");
        int n = 0;
        for (String h : ka.history()) {
            info.add("&8- &7" + h);
            if (++n >= 5) {
                break;
            }
        }
        set(4, Items.make(Material.FIREWORK_ROCKET, "&b&lEstado de KeyAll", info));

        set(10, Items.make(Material.LIME_CONCRETE, "&a&lEjecutar KeyAll", "&7Entrega a los jugadores de este servidor.", "", "&eClic (pide confirmación)"), e -> {
            if (!g.need(viewer, "squackscrates.keyall")) {
                return;
            }
            g.openConfirm(viewer, "&a&lConfirmar KeyAll", GuiManager.lore("&7Crate: &f" + ka.crateId(), "&7Cantidad: &f" + ka.amount(), "&7Alcance: &fEste servidor"),
                    () -> {
                        viewer.closeInventory();
                        ka.runLocal(viewer);
                    }, this::again);
        });
        set(11, Items.make(Material.CYAN_CONCRETE, "&b&lEjecutar KeyAll global", "&7Entrega en toda la network (Redis).", "", "&eClic (pide confirmación)"), e -> {
            if (!g.need(viewer, "squackscrates.keyall")) {
                return;
            }
            g.openConfirm(viewer, "&b&lConfirmar KeyAll global", GuiManager.lore("&7Crate: &f" + ka.crateId(), "&7Cantidad: &f" + ka.amount(), "&7Alcance: &fTODA la network"),
                    () -> {
                        viewer.closeInventory();
                        ka.runGlobal(viewer);
                    }, this::again);
        });
        set(12, Items.make(Material.PLAYER_HEAD, "&e&lEntregar llave personal", "&7Entrega lo configurado a un jugador.", "", "&eClic para elegir jugador"), e -> {
            if (!g.need(viewer, "squackscrates.keyall")) {
                return;
            }
            g.askText(viewer, "Escribe el nombre del jugador conectado:", s -> {
                Player t = Bukkit.getPlayerExact(s);
                if (t == null) {
                    Msg.send(viewer, "unknown-player", "%player%", s);
                    again();
                    return;
                }
                g.openConfirm(viewer, "&e&lConfirmar entrega personal", GuiManager.lore("&7Jugador: &f" + t.getName(), "&7Crate: &f" + ka.crateId(), "&7Cantidad: &f" + ka.amount()),
                        () -> {
                            ka.runPersonal(viewer, t);
                            again();
                        }, this::again);
            }, this::again);
        });
        set(13, Items.make(Material.CHEST, "&b&lSeleccionar crate", "&7Actual: &f" + ka.crateId(), "", "&eClic para elegir"), e ->
                g.pickCrate(viewer, "&b&lSQUACKS &8» &fCrate del KeyAll", cr -> {
                    ka.set("crate", cr.id);
                    Msg.send(viewer, "gui-saved");
                    again();
                }));
        set(14, Items.make(Material.GOLD_INGOT, "&b&lConfigurar cantidad", "&7Actual: &f" + ka.amount(), "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Cantidad de llaves por jugador (1-1000):", 1, 1000, v -> {
                    ka.set("amount", (int) Math.round(v));
                    again();
                }, this::again));
        set(15, Items.make(Material.BELL, "&b&lAnuncios: " + (ka.announcement() ? "&aON" : "&cOFF"), "&7Clic izq: alternar", "&7Clic der: editar mensaje de anuncio"), e -> {
            if (e.isRightClick()) {
                g.askText(viewer, "Escribe el anuncio (%amount%, %crate%):", s -> {
                    ka.set("messages.announcement", s);
                    again();
                }, this::again);
            } else {
                ka.set("announcement", !ka.announcement());
                redraw();
            }
        });
        set(16, Items.make(Material.CLOCK, "&b&lCuenta regresiva: &f" + ka.countdown() + "s", "&7Clic: cambiar (0 = desactivada)"), e ->
                g.askNumber(viewer, "Segundos de cuenta regresiva (0-60):", 0, 60, v -> {
                    ka.set("countdown", (int) Math.round(v));
                    again();
                }, this::again));
        set(19, Items.make(Material.NOTE_BLOCK, "&b&lSonido: " + (ka.sound() ? "&aON" : "&cOFF"), "&7Clic izq: alternar", "&7Clic der: elegir sonido de KeyAll"), e -> {
            if (e.isRightClick()) {
                Pickers.sound(g, viewer, key -> {
                    SoundSpec s = plugin.sounds().get("keyall");
                    s.key = key;
                    plugin.sounds().set("keyall", s);
                    again();
                }, this::again);
            } else {
                ka.set("sound", !ka.sound());
                redraw();
            }
        });
        set(20, Items.make(Material.HOPPER, "&b&lInventario lleno: &f" + ka.inventoryFull(), "&7pending = queda pendiente", "&7drop = se suelta al piso", "", "&eClic para alternar"), e -> {
            ka.set("delivery.inventory-full", ka.inventoryFull().equalsIgnoreCase("pending") ? "drop" : "pending");
            redraw();
        });
        set(21, Items.make(Material.REPEATER, "&b&lEntregas programadas: " + (ka.scheduleEnabled() ? "&aON" : "&cOFF"),
                "&7Cada &f" + ka.scheduleMinutes() + " &7minutos", "&7Clic izq: alternar", "&7Clic der: cambiar intervalo"), e -> {
            if (e.isRightClick()) {
                g.askNumber(viewer, "Intervalo en minutos (1-1440):", 1, 1440, v -> {
                    ka.set("schedule.interval-minutes", (int) Math.round(v));
                    again();
                }, this::again);
            } else {
                ka.set("schedule.enabled", !ka.scheduleEnabled());
                redraw();
            }
        });
        set(22, Items.make(Material.COMPASS, "&b&lProgramado en toda la red: " + (ka.scheduleGlobal() ? "&aSí" : "&cNo"), "", "&eClic para alternar"), e -> {
            ka.set("schedule.global", !ka.scheduleGlobal());
            redraw();
        });
        set(23, Items.make(ka.enabled() ? Material.LIME_DYE : Material.GRAY_DYE, "&b&lSistema KeyAll: " + (ka.enabled() ? "&aActivado" : "&cDesactivado"), "", "&eClic para alternar"), e -> {
            ka.set("enabled", !ka.enabled());
            redraw();
        });
        set(24, Items.make(Material.REDSTONE, "&c&lRecargar keyall.yml", "&eClic para recargar"), e -> {
            ka.reload();
            Msg.send(viewer, "keyall-reloaded");
            redraw();
        });
        set(36, Items.make(Material.BARRIER, "&cVolver"), e -> g.openMain(viewer));
        brand(40);
    }
}
