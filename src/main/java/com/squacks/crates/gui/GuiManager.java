package com.squacks.crates.gui;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.model.AnimationDef;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.KeyDef;
import com.squacks.crates.model.Reward;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Punto de entrada de todos los menus del panel administrativo y de la vista previa. */
public class GuiManager {

    public static class Choice {
        public final String value;
        public final ItemStack icon;

        public Choice(String value, ItemStack icon) {
            this.value = value;
            this.icon = icon;
        }
    }

    final SquackSCrates plugin;

    public GuiManager(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    // ---------------- utilidades ----------------

    boolean need(Player p, String perm) {
        if (p.hasPermission(perm)) {
            return true;
        }
        Msg.send(p, "no-permission");
        plugin.sounds().play(p, "error");
        return false;
    }

    void askText(Player p, String q, Consumer<String> ok, Runnable back) {
        plugin.prompts().ask(p, q, ok, back);
    }

    void askNumber(Player p, String q, double min, double max, Consumer<Double> ok, Runnable back) {
        plugin.prompts().ask(p, q, s -> {
            double v;
            try {
                v = Double.parseDouble(s.replace(',', '.'));
            } catch (NumberFormatException ex) {
                Msg.send(p, "invalid-number");
                back.run();
                return;
            }
            if (v < min || v > max || Double.isNaN(v)) {
                Msg.send(p, "invalid-number");
                back.run();
                return;
            }
            ok.accept(v);
        }, back);
    }

    static List<String> lore(String... l) {
        return new ArrayList<>(Arrays.asList(l));
    }

    public void refreshPreviews(String crateId) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof PreviewMenu) {
                PreviewMenu pm = (PreviewMenu) p.getOpenInventory().getTopInventory().getHolder();
                if (pm.crate.id.equals(crateId)) {
                    pm.redraw();
                }
            }
        }
    }

    /** Re-dibuja los menus de lista abiertos (nombre, estrellas, etc. se reflejan al instante). */
    public void refreshOpen() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                ((Menu) p.getOpenInventory().getTopInventory().getHolder()).redraw();
            }
        }
    }

    // ---------------- aperturas ----------------

    public void openMain(Player p) {
        if (need(p, "squackscrates.admin")) {
            new MainMenu(this, p).open();
        }
    }

    public void openCrates(Player p, int page) {
        if (need(p, "squackscrates.admin")) {
            new CratesMenu(this, p, page).open();
        }
    }

    public void openCrateEdit(Player p, Crate c) {
        if (need(p, "squackscrates.admin")) {
            new CrateEditMenu(this, p, c).open();
        }
    }

    public void openStars(Player p, Crate c) {
        if (need(p, "squackscrates.admin")) {
            new StarsMenu(this, p, c).open();
        }
    }

    public void openPreview(Player p, Crate c, int page) {
        new PreviewMenu(this, p, c, page).open();
    }

    public void openRewards(Player p, Crate c, int page) {
        if (need(p, "squackscrates.rewards")) {
            new RewardsMenu(this, p, c, page).open();
        }
    }

    public void openRewardEdit(Player p, Crate c, Reward r) {
        if (need(p, "squackscrates.rewards")) {
            new RewardEditMenu(this, p, c, r).open();
        }
    }

    public void openKeys(Player p) {
        if (need(p, "squackscrates.admin")) {
            new KeysMenu(this, p, 0).open();
        }
    }

    public void openKeyEdit(Player p, KeyDef k) {
        if (need(p, "squackscrates.admin")) {
            new KeyEditMenu(this, p, k).open();
        }
    }

    public void openKeyAll(Player p) {
        if (need(p, "squackscrates.admin")) {
            new KeyAllMenu(this, p).open();
        }
    }

    public void openAnimations(Player p) {
        if (need(p, "squackscrates.admin")) {
            new AnimationsMenu(this, p).open();
        }
    }

    public void openAnimEdit(Player p, AnimationDef d) {
        if (need(p, "squackscrates.admin")) {
            new AnimEditMenu(this, p, d).open();
        }
    }

    public void openParticles(Player p, Crate c) {
        if (need(p, "squackscrates.admin")) {
            new ParticleMenu(this, p, c, null).open();
        }
    }

    public void openParticles(Player p, AnimationDef d) {
        if (need(p, "squackscrates.admin")) {
            new ParticleMenu(this, p, null, d).open();
        }
    }

    public void openSounds(Player p, Crate crateOrNull) {
        if (need(p, "squackscrates.admin")) {
            new SoundsMenu(this, p, crateOrNull).open();
        }
    }

    public void openHolograms(Player p, Crate c) {
        if (p.hasPermission("squackscrates.hologram") || need(p, "squackscrates.admin")) {
            new HologramMenu(this, p, c).open();
        }
    }

    public void openGeneral(Player p) {
        if (need(p, "squackscrates.admin")) {
            new GeneralMenu(this, p).open();
        }
    }

    public void openStats(Player p) {
        if (need(p, "squackscrates.admin")) {
            new StatsMenu(this, p).open();
        }
    }

    public void openConfirm(Player p, String title, List<String> info, Runnable yes, Runnable no) {
        new ConfirmMenu(this, p, title, info, yes, no).open();
    }

    public void openChoice(Player p, String title, List<Choice> choices, Consumer<String> picked, Runnable back) {
        new ChoiceMenu(this, p, title, choices, picked, back, 0).open();
    }

    public void pickCrate(Player p, String title, Consumer<Crate> picked) {
        List<Choice> l = new ArrayList<>();
        for (Crate c : plugin.crates().all()) {
            l.add(new Choice(c.id, crateIcon(c)));
        }
        openChoice(p, title, l, id -> {
            Crate c = plugin.crates().get(id);
            if (c != null) {
                picked.accept(c);
            }
        }, () -> openMain(p));
    }

    ItemStack crateIcon(Crate c) {
        List<String> lore = new ArrayList<>();
        lore.add(Text.stars(c.stars) + " &7(" + Text.starsLabel(c.stars) + ")");
        lore.add("&7Rareza: " + c.rarity.colored());
        lore.add("&7Llave: &f" + c.keyId);
        lore.add("&7Recompensas: &f" + plugin.rewards().list(c.id).size());
        lore.add("&7Estado: " + (c.enabled ? "&aActivada" : "&cDesactivada"));
        lore.add("&7Material: &f" + c.material.name());
        lore.add("&7Ubicación: " + (c.location == null ? "&cSin establecer" : "&f" + c.location.getWorld().getName()
                + " " + c.location.getBlockX() + " " + c.location.getBlockY() + " " + c.location.getBlockZ()));
        if (!c.description.isEmpty()) {
            lore.add("");
            lore.addAll(c.description);
        }
        return Items.make(c.material, 1, c.name, lore, c.enabled);
    }

    /** Bloque al que mira el jugador. */
    Block target(Player p) {
        return p.getTargetBlockExact(6);
    }

    // =========================================================
    //  MENU PRINCIPAL
    // =========================================================
    static final class MainMenu extends Menu {
        private final GuiManager g;

        MainMenu(GuiManager g, Player p) {
            super(g.plugin, p, "&b&lSQUACKS &8» &fPanel de administración", 5);
            this.g = g;
        }

        @Override
        protected void build() {
            border(Material.BLUE_STAINED_GLASS_PANE);
            set(10, Items.make(Material.CHEST, "&b&lAdministrar Crates", "&7Crea, edita y elimina crates.", "", "&eClic para abrir"), e -> g.openCrates(viewer, 0));
            set(11, Items.make(Material.TRIPWIRE_HOOK, "&b&lAdministrar Llaves", "&7Crea y edita las llaves.", "", "&eClic para abrir"), e -> g.openKeys(viewer));
            set(12, Items.make(Material.DIAMOND, "&b&lAdministrar Recompensas", "&7Elige una crate y edita su contenido.", "", "&eClic para abrir"),
                    e -> g.pickCrate(viewer, "&b&lSQUACKS &8» &fElige la crate", c -> g.openRewards(viewer, c, 0)));
            set(13, Items.make(Material.FIREWORK_ROCKET, "&b&lSistema KeyAll", "&7Entrega llaves a todos los jugadores.", "", "&eClic para abrir"), e -> g.openKeyAll(viewer));
            set(14, Items.make(Material.NETHER_STAR, "&b&lConfigurar Estrellas", "&7Asigna de 1 a 5 estrellas.", "", "&eClic para abrir"),
                    e -> g.pickCrate(viewer, "&b&lSQUACKS &8» &fElige la crate", c -> g.openStars(viewer, c)));
            set(15, Items.make(Material.BLAZE_POWDER, "&b&lAnimaciones", "&7Edita las animaciones de apertura.", "", "&eClic para abrir"), e -> g.openAnimations(viewer));
            set(16, Items.make(Material.FIREWORK_STAR, "&b&lPartículas", "&7Efectos permanentes de cada crate.", "", "&eClic para abrir"),
                    e -> g.pickCrate(viewer, "&b&lSQUACKS &8» &fElige la crate", c -> g.openParticles(viewer, c)));
            set(19, Items.make(Material.NOTE_BLOCK, "&b&lSonidos", "&7Sonidos globales del plugin.", "", "&eClic para abrir"), e -> g.openSounds(viewer, null));
            set(20, Items.make(Material.NAME_TAG, "&b&lHologramas", "&7Textos flotantes de cada crate.", "", "&eClic para abrir"),
                    e -> g.pickCrate(viewer, "&b&lSQUACKS &8» &fElige la crate", c -> g.openHolograms(viewer, c)));
            set(21, Items.make(Material.COMPARATOR, "&b&lConfiguración General", "&7Ajustes de seguridad, red y rendimiento.", "", "&eClic para abrir"), e -> g.openGeneral(viewer));
            set(22, Items.make(Material.BOOK, "&b&lEstadísticas", "&7Aperturas, llaves y rarezas.", "", "&eClic para abrir"), e -> g.openStats(viewer));
            set(23, Items.make(Material.EMERALD, "&a&lGuardar Configuración", "&7Guarda todo y crea un respaldo.", "", "&eClic para guardar"), e -> {
                if (!g.need(viewer, "squackscrates.reload")) {
                    return;
                }
                plugin.cfg().backup();
                plugin.cfg().saveAll();
                plugin.data().flush();
                Msg.send(viewer, "saved");
            });
            set(24, Items.make(Material.REDSTONE, "&c&lRecargar Configuración", "&7Relee todos los archivos YAML.", "", "&eClic para recargar"), e -> {
                if (!g.need(viewer, "squackscrates.reload")) {
                    return;
                }
                plugin.reloadAll();
                Msg.send(viewer, "reloaded");
                redraw();
            });
            brand(40);
        }
    }

    // =========================================================
    //  LISTA DE CRATES
    // =========================================================
    static final class CratesMenu extends Menu {
        private final GuiManager g;
        private int page;

        CratesMenu(GuiManager g, Player p, int page) {
            super(g.plugin, p, "&b&lSQUACKS &8» &fCrates", 6);
            this.g = g;
            this.page = page;
        }

        @Override
        protected void build() {
            List<Crate> all = plugin.crates().all();
            int per = 45;
            int pages = Math.max(1, (all.size() + per - 1) / per);
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < per; i++) {
                int idx = page * per + i;
                if (idx >= all.size()) {
                    break;
                }
                Crate c = all.get(idx);
                ItemStack icon = Items.withLore(g.crateIcon(c), Arrays.asList("", "&eClic izquierdo: &fEditar", "&eClic derecho: &fVista previa"));
                set(i, icon, e -> {
                    if (e.isRightClick()) {
                        g.openPreview(viewer, c, 0);
                    } else {
                        g.openCrateEdit(viewer, c);
                    }
                });
            }
            for (int i = 45; i < 54; i++) {
                set(i, Items.make(Material.BLUE_STAINED_GLASS_PANE, " "));
            }
            set(45, Items.make(Material.ARROW, "&e« Página anterior"), e -> {
                page--;
                redraw();
            });
            set(47, Items.make(Material.BARRIER, "&cVolver"), e -> g.openMain(viewer));
            set(49, Items.make(Material.LIME_DYE, "&a&lCrear nueva crate", "&7Formulario por chat paso a paso."), e -> {
                if (g.need(viewer, "squackscrates.create")) {
                    CreateFlow.start(g, viewer);
                }
            });
            set(51, Items.make(Material.PAPER, "&fPágina &b" + (page + 1) + "&7/&b" + pages));
            set(53, Items.make(Material.ARROW, "&eSiguiente página »"), e -> {
                page++;
                redraw();
            });
            if (page <= 0) {
                set(45, Items.make(Material.BLUE_STAINED_GLASS_PANE, " "));
            }
            if (page >= pages - 1) {
                set(53, Items.make(Material.BLUE_STAINED_GLASS_PANE, " "));
            }
        }
    }

    // =========================================================
    //  EDITAR CRATE
    // =========================================================
    static final class CrateEditMenu extends Menu {
        private final GuiManager g;
        private final Crate c;

        CrateEditMenu(GuiManager g, Player p, Crate c) {
            super(g.plugin, p, "&b&lSQUACKS &8» &fEditar: &b" + c.id, 5);
            this.g = g;
            this.c = c;
        }

        private void again() {
            g.openCrateEdit(viewer, c);
        }

        @Override
        protected void build() {
            border(Material.BLUE_STAINED_GLASS_PANE);
            set(4, g.crateIcon(c));
            set(10, Items.make(Material.NAME_TAG, "&b&lCambiar nombre", "&7Actual: &r" + c.name, "&7Soporta &f&#RRGGBB &7y &f<gradient:#a:#b>", "", "&eClic para editar"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                g.askText(viewer, "Escribe el nuevo nombre (puedes usar colores HEX y <gradient:#00C6FF:#0072FF>texto</gradient>):", s -> {
                    c.name = s;
                    plugin.crates().save(c);
                    plugin.holograms().refresh(c);
                    Msg.send(viewer, "gui-saved");
                    again();
                }, this::again);
            });
            set(11, Items.make(c.material, "&b&lCambiar material", "&7Actual: &f" + c.material.name(), "", "&eClic para editar"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                g.askText(viewer, "Escribe el nombre del material (ej: CHEST, ENDER_CHEST, BEACON):", s -> {
                    Material m = Items.mat(s, null);
                    if (m == null) {
                        Msg.send(viewer, "gui-invalid-material");
                    } else {
                        c.material = m;
                        plugin.crates().save(c);
                        Msg.send(viewer, "gui-saved");
                    }
                    again();
                }, this::again);
            });
            set(12, Items.make(Material.WRITABLE_BOOK, "&b&lCambiar descripción", "&7Usa &f| &7para separar lineas.", "", "&eClic para editar"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                g.askText(viewer, "Escribe la descripción (separa lineas con |):", s -> {
                    c.description = new ArrayList<>(Arrays.asList(s.split("\\|")));
                    plugin.crates().save(c);
                    Msg.send(viewer, "gui-saved");
                    again();
                }, this::again);
            });
            set(13, Items.make(Material.NETHER_STAR, "&b&lConfigurar estrellas", "&7Actual: " + Text.stars(c.stars), "", "&eClic para editar"), e -> g.openStars(viewer, c));
            set(14, Items.make(Material.TRIPWIRE_HOOK, "&b&lConfigurar llave", "&7Actual: &f" + c.keyId, "", "&eClic para elegir otra llave"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                List<Choice> l = new ArrayList<>();
                for (KeyDef k : plugin.keys().all()) {
                    l.add(new Choice(k.id, Items.make(k.material, k.name, "&7ID: &f" + k.id)));
                }
                g.openChoice(viewer, "&b&lSQUACKS &8» &fLlave de la crate", l, id -> {
                    c.keyId = id;
                    plugin.crates().save(c);
                    plugin.holograms().refresh(c);
                    Msg.send(viewer, "gui-saved");
                    again();
                }, this::again);
            });
            set(15, Items.make(Material.BLAZE_POWDER, "&b&lConfigurar animación", "&7Actual: &f" + c.animation, "", "&eClic para elegir"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                List<Choice> l = new ArrayList<>();
                for (AnimationDef d : plugin.anims().all()) {
                    l.add(new Choice(d.id, Items.make(Material.BLAZE_POWDER, "&b" + d.id, "&7Tipo: &f" + d.type, "&7Duración: &f" + d.duration + " ticks")));
                }
                g.openChoice(viewer, "&b&lSQUACKS &8» &fAnimación de la crate", l, id -> {
                    c.animation = id;
                    plugin.crates().save(c);
                    Msg.send(viewer, "gui-saved");
                    again();
                }, this::again);
            });
            set(16, Items.make(Material.DIAMOND, "&b&lRareza de la crate", "&7Actual: " + c.rarity.colored(), "", "&eClic izq/der: cambiar"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                c.rarity = e.isRightClick() ? c.rarity.prev() : c.rarity.next();
                plugin.crates().save(c);
                plugin.holograms().refresh(c);
                redraw();
            });
            set(19, Items.make(Material.FIREWORK_STAR, "&b&lConfigurar efectos", "&7Partículas permanentes de la crate.", "", "&eClic para editar"), e -> g.openParticles(viewer, c));
            set(20, Items.make(Material.NOTE_BLOCK, "&b&lConfigurar sonidos", "&7Sonidos propios de esta crate.", "", "&eClic para editar"), e -> g.openSounds(viewer, c));
            set(21, Items.make(Material.OAK_SIGN, "&b&lHolograma", "&7Textos flotantes.", "", "&eClic para editar"), e -> g.openHolograms(viewer, c));
            set(22, Items.make(Material.COMPASS, "&b&lConfigurar ubicación", "&7Mira el bloque que será la crate", "&7y haz clic aquí.", "",
                    c.location == null ? "&cSin establecer" : "&7Actual: &f" + c.location.getBlockX() + " " + c.location.getBlockY() + " " + c.location.getBlockZ()), e -> {
                if (!g.need(viewer, "squackscrates.setcrate")) {
                    return;
                }
                Block b = g.target(viewer);
                viewer.closeInventory();
                if (b == null || b.getType().isAir()) {
                    Msg.send(viewer, "crate-look-block");
                    return;
                }
                plugin.crates().setLocation(c, b.getLocation());
                Msg.send(viewer, "crate-location-set", "%crate%", c.id);
                Bukkit.getScheduler().runTask(plugin, this::again);
            });
            set(23, Items.make(c.enabled ? Material.LIME_DYE : Material.GRAY_DYE, c.enabled ? "&a&lActivada" : "&c&lDesactivada", "", "&eClic para alternar"), e -> {
                if (!g.need(viewer, "squackscrates.edit")) {
                    return;
                }
                c.enabled = !c.enabled;
                plugin.crates().save(c);
                plugin.holograms().refresh(c);
                redraw();
            });
            set(24, Items.make(Material.ENDER_EYE, "&b&lAbrir vista previa", "", "&eClic para abrir"), e -> g.openPreview(viewer, c, 0));
            set(25, Items.make(Material.DIAMOND, "&b&lRecompensas", "&7Actuales: &f" + plugin.rewards().list(c.id).size(), "", "&eClic para administrar"), e -> g.openRewards(viewer, c, 0));
            set(28, Items.make(Material.FIREWORK_ROCKET, "&b&lProbar animación", "&7No consume llave ni entrega premio.", "", "&eClic para probar"), e -> {
                if (plugin.rewards().list(c.id).isEmpty()) {
                    Msg.send(viewer, "crate-no-rewards");
                    return;
                }
                AnimationDef d = plugin.anims().get(c.animation);
                viewer.closeInventory();
                plugin.anims().test(viewer, c, d);
            });
            set(29, Items.make(c.rarityEffects ? Material.GLOWSTONE_DUST : Material.GUNPOWDER, "&b&lEfectos de rareza: " + (c.rarityEffects ? "&aON" : "&cOFF"),
                    "&7Celebraciones, fuegos y rayos al ganar.", "", "&eClic para alternar"), e -> {
                c.rarityEffects = !c.rarityEffects;
                plugin.crates().save(c);
                redraw();
            });
            set(34, Items.make(Material.TNT, "&c&lEliminar crate", "&7Esta acción no se puede deshacer.", "", "&eClic para eliminar"), e -> {
                if (!g.need(viewer, "squackscrates.delete")) {
                    return;
                }
                g.openConfirm(viewer, "&c&lEliminar " + c.id, lore("&7Se eliminara la crate, sus", "&7recompensas y su holograma."), () -> {
                    plugin.crates().delete(c.id);
                    Msg.send(viewer, "crate-deleted", "%crate%", c.id);
                    g.openCrates(viewer, 0);
                }, this::again);
            });
            set(36, Items.make(Material.BARRIER, "&cVolver"), e -> g.openCrates(viewer, 0));
            brand(40);
        }
    }

    // =========================================================
    //  ESTRELLAS
    // =========================================================
    static final class StarsMenu extends Menu {
        private final GuiManager g;
        private final Crate c;

        StarsMenu(GuiManager g, Player p, Crate c) {
            super(g.plugin, p, "&b&lSQUACKS &8» &fEstrellas: &b" + c.id, 3);
            this.g = g;
            this.c = c;
        }

        @Override
        protected void build() {
            fill(Material.BLUE_STAINED_GLASS_PANE);
            set(4, g.crateIcon(c));
            for (int i = 1; i <= 5; i++) {
                final int n = i;
                boolean on = i <= c.stars;
                set(10 + i, Items.make(on ? Material.NETHER_STAR : Material.GRAY_DYE, 1,
                        (on ? "&6" : "&7") + i + (i == 1 ? " estrella" : " estrellas"),
                        lore(Text.stars(i), "&7" + Text.starsLabel(i), "", "&eClic para asignar"), on), e -> {
                    if (!g.need(viewer, "squackscrates.stars")) {
                        return;
                    }
                    c.stars = n;
                    plugin.crates().save(c);
                    plugin.holograms().refresh(c);
                    g.refreshOpen();
                    Msg.send(viewer, "gui-saved");
                });
            }
            set(18, Items.make(Material.BARRIER, "&cVolver"), e -> g.openCrateEdit(viewer, c));
            brand(22);
        }
    }

    // =========================================================
    //  SELECTOR GENERICO
    // =========================================================
    static final class ChoiceMenu extends Menu {
        private final GuiManager g;
        private final List<Choice> choices;
        private final Consumer<String> picked;
        private final Runnable back;
        private int page;

        ChoiceMenu(GuiManager g, Player p, String title, List<Choice> choices, Consumer<String> picked, Runnable back, int page) {
            super(g.plugin, p, title, 6);
            this.g = g;
            this.choices = choices;
            this.picked = picked;
            this.back = back;
            this.page = page;
        }

        @Override
        protected void build() {
            int per = 45;
            int pages = Math.max(1, (choices.size() + per - 1) / per);
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < per; i++) {
                int idx = page * per + i;
                if (idx >= choices.size()) {
                    break;
                }
                Choice ch = choices.get(idx);
                set(i, ch.icon, e -> picked.accept(ch.value));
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
            set(49, Items.make(Material.BARRIER, "&cVolver"), e -> back.run());
            set(48, Items.make(Material.PAPER, "&fPágina &b" + (page + 1) + "&7/&b" + pages));
            if (page < pages - 1) {
                set(53, Items.make(Material.ARROW, "&eSiguiente »"), e -> {
                    page++;
                    redraw();
                });
            }
        }
    }

    // =========================================================
    //  CONFIRMACION
    // =========================================================
    static final class ConfirmMenu extends Menu {
        private final List<String> info;
        private final Runnable yes;
        private final Runnable no;

        ConfirmMenu(GuiManager g, Player p, String title, List<String> info, Runnable yes, Runnable no) {
            super(g.plugin, p, title, 3);
            this.info = info;
            this.yes = yes;
            this.no = no;
        }

        @Override
        protected void build() {
            fill(Material.GRAY_STAINED_GLASS_PANE);
            set(13, Items.make(Material.PAPER, "&e&lConfirmación", info));
            set(11, Items.make(Material.LIME_CONCRETE, "&a&lConfirmar", "&7Clic para ejecutar"), e -> yes.run());
            set(15, Items.make(Material.RED_CONCRETE, "&c&lCancelar", "&7Clic para volver"), e -> no.run());
        }
    }

    // =========================================================
    //  VISTA PREVIA (publica)
    // =========================================================
    static final class PreviewMenu extends Menu {
        private final GuiManager g;
        final Crate crate;
        private int page;

        PreviewMenu(GuiManager g, Player p, Crate c, int page) {
            super(g.plugin, p, "&b&lSQUACKS &8» &fContenido: " + c.name, 6);
            this.g = g;
            this.crate = c;
            this.page = page;
        }

        @Override
        protected void build() {
            List<Reward> rs = new ArrayList<>(plugin.rewards().list(crate.id));
            rs.sort((a, b) -> Double.compare(a.weight, b.weight));
            int per = 45;
            int pages = Math.max(1, (rs.size() + per - 1) / per);
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < per; i++) {
                int idx = page * per + i;
                if (idx >= rs.size()) {
                    break;
                }
                Reward r = rs.get(idx);
                List<String> extra = new ArrayList<>();
                extra.add("");
                extra.add("&7Probabilidad: &b" + Text.pct(plugin.rewards().percent(crate.id, r)));
                extra.add("&7Rareza: " + r.rarity.colored());
                extra.add("&7Cantidad: &f" + r.item.getAmount());
                if (!r.giveItem) {
                    extra.add("&dPremio especial");
                }
                set(i, Items.withLore(r.item, extra));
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
            set(49, Items.make(crate.material, 1, crate.name, lore(Text.stars(crate.stars), "&7Rareza: " + crate.rarity.colored(),
                    "&7Recompensas: &f" + rs.size(), "&7Llave: &f" + crate.keyId, "", "&8SQUACKS STUDIO"), true));
            set(48, Items.make(Material.PAPER, "&fPágina &b" + (page + 1) + "&7/&b" + pages));
            set(50, Items.make(Material.BARRIER, "&cCerrar"), e -> viewer.closeInventory());
            if (page < pages - 1) {
                set(53, Items.make(Material.ARROW, "&eSiguiente »"), e -> {
                    page++;
                    redraw();
                });
            }
        }
    }

    // =========================================================
    //  FORMULARIO DE CREACION
    // =========================================================
    static final class CreateFlow {
        private CreateFlow() {
        }

        static void start(GuiManager g, Player p) {
            SquackSCrates pl = g.plugin;
            Runnable cancel = () -> g.openCrates(p, 0);
            g.askText(p, "&b[1/7] &fEscribe el &bID &fde la crate (minusculas, sin espacios):", id0 -> {
                String id = id0.toLowerCase();
                if (!Text.validId(id)) {
                    Msg.send(p, "invalid-id");
                    cancel.run();
                    return;
                }
                if (pl.crates().get(id) != null) {
                    Msg.send(p, "crate-exists", "%crate%", id);
                    cancel.run();
                    return;
                }
                g.askText(p, "&b[2/7] &fEscribe el &bnombre &f(admite HEX y degradados):", name ->
                        g.askText(p, "&b[3/7] &fEscribe la &bdescripción &f(separa lineas con |):", desc ->
                                g.askText(p, "&b[4/7] &fEscribe el &bmaterial &f(ej: CHEST):", matS -> {
                                    Material mat = Items.mat(matS, null);
                                    if (mat == null) {
                                        Msg.send(p, "gui-invalid-material");
                                        cancel.run();
                                        return;
                                    }
                                    g.askNumber(p, "&b[5/7] &fEscribe las &bestrellas &f(1-5):", 1, 5, stars ->
                                            g.askText(p, "&b[6/7] &fTipo de llave: escribe &bnueva &fpara crear una llave propia o el ID de una existente ("
                                                    + String.join(", ", pl.keys().ids()) + "):", keyS -> {
                                                String keyId = keyS.toLowerCase();
                                                if (keyId.equals("nueva") || keyId.equals("new")) {
                                                    keyId = id;
                                                }
                                                if (pl.keys().get(keyId) == null) {
                                                    KeyDef k = pl.keys().create(keyId);
                                                    k.name = "&b&lLlave " + name;
                                                    k.lore = new ArrayList<>(Arrays.asList("&7Abre la crate %crate%", "", "&fHaz clic derecho sobre la crate", "&8SQUACKS STUDIO"));
                                                    pl.keys().save(k);
                                                }
                                                final String finalKey = keyId;
                                                List<Choice> anims = new ArrayList<>();
                                                for (AnimationDef d : pl.anims().all()) {
                                                    anims.add(new Choice(d.id, Items.make(Material.BLAZE_POWDER, "&b" + d.id, "&7Tipo: &f" + d.type)));
                                                }
                                                g.openChoice(p, "&b&lSQUACKS &8» &f[7/7] Animación", anims, animId -> {
                                                    Crate c = pl.crates().create(id);
                                                    c.name = name;
                                                    c.description = new ArrayList<>(Arrays.asList(desc.split("\\|")));
                                                    c.material = mat;
                                                    c.stars = (int) Math.round(stars);
                                                    c.keyId = finalKey;
                                                    c.animation = animId;
                                                    pl.crates().save(c);
                                                    Msg.send(p, "crate-created", "%crate%", id);
                                                    Msg.plain(p, "&7Ahora establece su ubicacion y agrega recompensas desde el editor.");
                                                    g.openCrateEdit(p, c);
                                                }, cancel);
                                            }, cancel), cancel);
                                }, cancel), cancel), cancel);
            }, cancel);
        }
    }
}
