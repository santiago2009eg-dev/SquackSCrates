package com.squacks.crates.gui;

import com.squacks.crates.manager.HologramManager;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.manager.SoundManager;
import com.squacks.crates.model.AnimationDef;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.ParticleSpec;
import com.squacks.crates.model.Rarity;
import com.squacks.crates.model.SoundSpec;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.List;
import java.util.Map;

/** Lista de animaciones. */
final class AnimationsMenu extends Menu {

    private final GuiManager g;

    AnimationsMenu(GuiManager g, Player p) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fAnimaciones", 4);
        this.g = g;
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        int slot = 10;
        for (AnimationDef d : plugin.anims().all()) {
            if (slot % 9 == 8) {
                slot += 2;
            }
            set(slot++, Items.make(Material.BLAZE_POWDER, "&b&l" + d.id, "&7Tipo: &f" + d.type, "&7Duración: &f" + d.duration + " ticks", "&7Velocidad: &f" + d.speed,
                    "&7Saltable: " + (d.skippable ? "&aSí" : "&cNo"), "", "&eClic para editar"), e -> g.openAnimEdit(viewer, d));
        }
        set(27, Items.make(Material.BARRIER, "&cVolver"), e -> g.openMain(viewer));
        brand(31);
    }
}

/** Editor de una animacion. */
final class AnimEditMenu extends Menu {

    private final GuiManager g;
    private final AnimationDef d;

    AnimEditMenu(GuiManager g, Player p, AnimationDef d) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fAnimación: &b" + d.id, 5);
        this.g = g;
        this.d = d;
    }

    private void again() {
        g.openAnimEdit(viewer, d);
    }

    private void saved() {
        plugin.anims().save(d);
        Msg.send(viewer, "gui-saved");
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        set(10, Items.make(Material.BLAZE_POWDER, "&b&lSeleccionar animación (tipo)", "&7Actual: &f" + d.type, "", "&eClic izq/der: cambiar tipo"), e -> {
            List<String> types = Arrays.asList(AnimationDef.TYPES);
            int i = types.indexOf(d.type);
            i = e.isRightClick() ? (i - 1 + types.size()) % types.size() : (i + 1) % types.size();
            d.type = types.get(i);
            saved();
            redraw();
        });
        set(11, Items.make(Material.CLOCK, "&b&lCambiar duración", "&7Actual: &f" + d.duration + " ticks &8(" + (d.duration / 20.0) + "s)", "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Duración en ticks (20-600, 20 ticks = 1 segundo):", 20, 600, v -> {
                    d.duration = (int) Math.round(v);
                    saved();
                    again();
                }, this::again));
        set(12, Items.make(Material.SUGAR, "&b&lCambiar velocidad", "&7Actual: &f" + d.speed + "x", "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Velocidad (0.25-4.0, 1.0 = normal):", 0.25, 4.0, v -> {
                    d.speed = v;
                    saved();
                    again();
                }, this::again));
        set(13, Items.make(Material.OAK_SIGN, "&b&lConfigurar títulos", "&7Título: &r" + d.title, "&7Subtítulo: &r" + d.subtitle,
                "&7Final: &r" + d.revealTitle + " &8/ &r" + d.revealSubtitle, "", "&eClic izq: título/subtítulo", "&eClic der: títulos finales"), e -> {
            if (e.isRightClick()) {
                g.askText(viewer, "Título final (%reward%, %rarity%, %crate%, %player%):", t -> g.askText(viewer, "Subtítulo final:", st -> {
                    d.revealTitle = t;
                    d.revealSubtitle = st;
                    saved();
                    again();
                }, this::again), this::again);
            } else {
                g.askText(viewer, "Título de inicio (%crate%, %player%):", t -> g.askText(viewer, "Subtítulo de inicio:", st -> {
                    d.title = t;
                    d.subtitle = st;
                    saved();
                    again();
                }, this::again), this::again);
            }
        });
        set(14, Items.make(d.skippable ? Material.LIME_DYE : Material.GRAY_DYE, "&b&lOpción de saltar: " + (d.skippable ? "&aON" : "&cOFF"),
                "&7Requiere el permiso squackscrates.skipanimation", "", "&eClic para alternar"), e -> {
            d.skippable = !d.skippable;
            saved();
            redraw();
        });
        set(15, Items.make(Material.FIREWORK_STAR, "&b&lConfigurar partículas", "&7Efectos de la fase principal.", "", "&eClic para editar"), e -> g.openParticles(viewer, d));
        set(16, Items.make(d.particles.enabled ? Material.GLOWSTONE_DUST : Material.GUNPOWDER, "&b&lEfectos de partículas: " + (d.particles.enabled ? "&aON" : "&cOFF"), "", "&eClic para alternar"), e -> {
            d.particles.enabled = !d.particles.enabled;
            saved();
            redraw();
        });
        set(19, Items.make(Material.NOTE_BLOCK, "&b&lConfigurar sonidos", "&7Sonidos globales de apertura.", "", "&eClic para editar"), e -> g.openSounds(viewer, null));
        set(20, Items.make(Material.PAINTING, "&b&lTítulo del menú (ruleta/selector)", "&7Actual: &r" + d.guiTitle, "", "&eClic para editar"), e ->
                g.askText(viewer, "Título del inventario de la animación:", s -> {
                    d.guiTitle = s;
                    saved();
                    again();
                }, this::again));
        set(22, Items.glow(Items.make(Material.FIREWORK_ROCKET, "&a&lPrevisualizar animación", "&7No consume llaves ni entrega premios.", "", "&eClic para elegir crate y probar")), e ->
                g.pickCrate(viewer, "&b&lSQUACKS &8» &fProbar con la crate...", cr -> {
                    viewer.closeInventory();
                    plugin.anims().test(viewer, cr, d);
                }));
        set(36, Items.make(Material.BARRIER, "&cVolver"), e -> g.openAnimations(viewer));
        brand(40);
    }
}

/** Editor de particulas (efecto permanente de una crate o particulas de una animacion). */
final class ParticleMenu extends Menu {

    private final GuiManager g;
    private final Crate crate;
    private final AnimationDef anim;
    private final ParticleSpec work;

    ParticleMenu(GuiManager g, Player p, Crate crate, AnimationDef anim) {
        this(g, p, crate, anim, (crate != null ? crate.idle : anim.particles).copy());
    }

    ParticleMenu(GuiManager g, Player p, Crate crate, AnimationDef anim, ParticleSpec work) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fPartículas: &b" + (crate != null ? crate.id : anim.id), 5);
        this.g = g;
        this.crate = crate;
        this.anim = anim;
        this.work = work;
    }

    private void again() {
        new ParticleMenu(g, viewer, crate, anim, work).open();
    }

    private void leave() {
        if (crate != null) {
            g.openCrateEdit(viewer, crate);
        } else {
            g.openAnimEdit(viewer, anim);
        }
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        set(10, Items.make(work.enabled ? Material.LIME_DYE : Material.GRAY_DYE, "&b&lEfecto: " + (work.enabled ? "&aActivado" : "&cDesactivado"), "", "&eClic para alternar"), e -> {
            work.enabled = !work.enabled;
            redraw();
        });
        set(11, Items.make(Material.FIREWORK_STAR, "&b&lTipo de partícula", "&7Actual: &f" + work.type, "", "&eClic para elegir"), e ->
                Pickers.particle(g, viewer, name -> {
                    work.type = name;
                    again();
                }, this::again));
        set(12, Items.make(Material.COMPASS, "&b&lForma", "&7Actual: &f" + work.style, "", "&eClic izq/der: cambiar"), e -> {
            List<String> st = Arrays.asList(ParticleSpec.STYLES);
            int i = Math.max(0, st.indexOf(work.style.toUpperCase(Locale.ROOT)));
            i = e.isRightClick() ? (i - 1 + st.size()) % st.size() : (i + 1) % st.size();
            work.style = st.get(i);
            redraw();
        });
        set(13, Items.make(Material.GLOWSTONE_DUST, "&b&lCantidad", "&7Actual: &f" + work.count, "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Cantidad de partículas por dibujo (1-200):", 1, 200, v -> {
                    work.count = (int) Math.round(v);
                    again();
                }, this::again));
        set(14, Items.make(Material.SUGAR, "&b&lVelocidad", "&7Actual: &f" + work.speed, "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Velocidad (0-5):", 0, 5, v -> {
                    work.speed = v;
                    again();
                }, this::again));
        set(15, Items.make(Material.HEART_OF_THE_SEA, "&b&lRadio", "&7Actual: &f" + work.radius, "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Radio en bloques (0.1-12):", 0.1, 12, v -> {
                    work.radius = v;
                    again();
                }, this::again));
        set(16, Items.make(Material.LADDER, "&b&lAltura", "&7Actual: &f" + work.height, "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Altura en bloques (0.1-20):", 0.1, 20, v -> {
                    work.height = v;
                    again();
                }, this::again));
        set(19, Items.make(Material.CLOCK, "&b&lFrecuencia", "&7Cada &f" + work.frequency + " &7ticks (mayor = menos lag)", "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Cada cuántos ticks se dibuja (1-100):", 1, 100, v -> {
                    work.frequency = (int) Math.round(v);
                    again();
                }, this::again));
        set(20, Items.make(Material.RED_DYE, "&b&lColor", "&7Actual: " + Text.colorTag(work.color) + work.color, "&7Se aplica a partículas que admiten color", "", "&eClic para editar"), e ->
                g.askText(viewer, "Escribe el color HEX (ej: #00C8FF):", s -> {
                    if (!s.matches("#[0-9a-fA-F]{6}")) {
                        Msg.send(viewer, "gui-invalid-value");
                    } else {
                        work.color = s;
                    }
                    again();
                }, this::again));
        set(24, Items.glow(Items.make(Material.ENDER_EYE, "&a&lVisualizar cambios", "&7Dibuja el efecto delante de ti 6 segundos", "&7sin guardar.", "", "&eClic para ver")), e -> {
            viewer.closeInventory();
            plugin.effects().preview(viewer, work, 6);
        });
        set(30, Items.make(Material.LIME_CONCRETE, "&a&lGuardar", "&eClic para guardar los cambios"), e -> {
            if (crate != null) {
                crate.idle = work.copy();
                plugin.crates().save(crate);
            } else {
                anim.particles = work.copy();
                plugin.anims().save(anim);
            }
            Msg.send(viewer, "gui-saved");
            leave();
        });
        set(32, Items.make(Material.RED_CONCRETE, "&c&lCancelar", "&eClic para descartar los cambios"), e -> {
            Msg.send(viewer, "gui-cancelled");
            leave();
        });
        set(36, Items.make(Material.BARRIER, "&cVolver (sin guardar)"), e -> leave());
        brand(40);
    }
}

/** Lista de sonidos (globales o de una crate). */
final class SoundsMenu extends Menu {

    private final GuiManager g;
    private final Crate crate;

    SoundsMenu(GuiManager g, Player p, Crate crate) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fSonidos" + (crate == null ? "" : ": &b" + crate.id), 6);
        this.g = g;
        this.crate = crate;
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        int slot = 10;
        for (String action : SoundManager.ACTIONS) {
            if (slot % 9 == 8) {
                slot += 2;
            }
            boolean override = crate != null && crate.sounds.containsKey(action);
            SoundSpec s = override ? crate.sounds.get(action) : plugin.sounds().get(action);
            set(slot++, Items.make(Material.NOTE_BLOCK, "&b&l" + SoundEditMenu.label(action),
                    "&7Sonido: &f" + s.key, "&7Volumen: &f" + String.format(Locale.US, "%.1f", s.volume), "&7Tono: &f" + String.format(Locale.US, "%.1f", s.pitch),
                    crate == null ? "" : (override ? "&6(personalizado en esta crate)" : "&8(usa el global)"), "&eClic para editar"),
                    e -> new SoundEditMenu(g, viewer, crate, action).open());
        }
        set(45, Items.make(Material.BARRIER, "&cVolver"), e -> {
            if (crate != null) {
                g.openCrateEdit(viewer, crate);
            } else {
                g.openMain(viewer);
            }
        });
        if (crate == null) {
            set(49, Items.make(plugin.sounds().enabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                    "&b&lSonidos del plugin: " + (plugin.sounds().enabled() ? "&aON" : "&cOFF"), "", "&eClic para alternar"), e -> {
                plugin.sounds().setEnabled(!plugin.sounds().enabled());
                redraw();
            });
        } else {
            brand(49);
        }
    }
}

/** Editor de un sonido concreto. */
final class SoundEditMenu extends Menu {

    private final GuiManager g;
    private final Crate crate;
    private final String action;

    SoundEditMenu(GuiManager g, Player p, Crate crate, String action) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fSonido: &b" + action, 4);
        this.g = g;
        this.crate = crate;
        this.action = action;
    }

    static String label(String action) {
        switch (action) {
            case "interact":
                return "Interacción con la crate";
            case "key-use":
                return "Uso de llave";
            case "open-start":
                return "Inicio de apertura";
            case "roulette-tick":
                return "Ruleta (cada giro)";
            case "select":
                return "Selección del premio";
            case "reward-common":
                return "Premio común";
            case "reward-uncommon":
                return "Premio poco común";
            case "reward-rare":
                return "Premio raro";
            case "reward-epic":
                return "Premio épico";
            case "reward-legendary":
                return "Premio legendario";
            case "reward-mythic":
                return "Premio mítico";
            case "keyall":
                return "KeyAll";
            case "key-receive":
                return "Entrega de llave";
            case "countdown":
                return "Cuenta regresiva";
            case "error":
                return "Error";
            default:
                return "Clic en menús";
        }
    }

    private SoundSpec current() {
        if (crate != null && crate.sounds.containsKey(action)) {
            return crate.sounds.get(action);
        }
        return plugin.sounds().get(action);
    }

    private void apply(SoundSpec s) {
        if (crate != null) {
            crate.sounds.put(action, s);
            plugin.crates().save(crate);
        } else {
            plugin.sounds().set(action, s);
        }
    }

    @Override
    protected void build() {
        fill(Material.BLUE_STAINED_GLASS_PANE);
        SoundSpec s = current();
        set(4, Items.make(Material.NOTE_BLOCK, "&b&l" + label(action), "&7Se reproduce en: &f" + action,
                "&7Sonido: &f" + s.key, "&7Volumen: &f" + String.format(Locale.US, "%.1f", s.volume), "&7Tono: &f" + String.format(Locale.US, "%.1f", s.pitch)));
        set(11, Items.make(Material.JUKEBOX, "&b&lCambiar sonido", "&eClic para elegir"), e ->
                Pickers.sound(g, viewer, key -> {
                    SoundSpec n = current().copy();
                    n.key = key;
                    apply(n);
                    new SoundEditMenu(g, viewer, crate, action).open();
                }, () -> new SoundEditMenu(g, viewer, crate, action).open()));
        set(12, Items.make(Material.PAPER, "&b&lVolumen: &f" + String.format(Locale.US, "%.1f", s.volume), "&eClic izq: +0.1", "&eClic der: -0.1"), e -> {
            SoundSpec n = current().copy();
            n.volume = (float) Math.max(0.0, Math.min(3.0, n.volume + (e.isRightClick() ? -0.1 : 0.1)));
            apply(n);
            redraw();
        });
        set(13, Items.make(Material.COMPARATOR, "&b&lTono: &f" + String.format(Locale.US, "%.1f", s.pitch), "&eClic izq: +0.1", "&eClic der: -0.1"), e -> {
            SoundSpec n = current().copy();
            n.pitch = (float) Math.max(0.5, Math.min(2.0, n.pitch + (e.isRightClick() ? -0.1 : 0.1)));
            apply(n);
            redraw();
        });
        set(14, Items.glow(Items.make(Material.BELL, "&a&lProbar sonido", "&eClic para escuchar")), e -> current().play(viewer));
        if (crate != null) {
            set(15, Items.make(Material.BARRIER, "&c&lQuitar personalización", "&7Vuelve a usar el sonido global.", "", "&eClic para restablecer"), e -> {
                crate.sounds.remove(action);
                plugin.crates().save(crate);
                redraw();
            });
        }
        set(27, Items.make(Material.BARRIER, "&cVolver"), e -> new SoundsMenu(g, viewer, crate).open());
    }
}

/** Editor de hologramas de una crate. */
final class HologramMenu extends Menu {

    private final GuiManager g;
    private final Crate crate;

    HologramMenu(GuiManager g, Player p, Crate crate) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fHolograma: &b" + crate.id, 6);
        this.g = g;
        this.crate = crate;
    }

    private void again() {
        g.openHolograms(viewer, crate);
    }

    @Override
    protected void build() {
        HologramManager.HoloCfg h = plugin.holograms().get(crate.id);
        border(Material.BLUE_STAINED_GLASS_PANE);
        set(4, Items.make(Material.NAME_TAG, "&b&lPlaceholders", "&f%name% %stars% %rarity%", "&f%key% %rewards% %crate_id%", "&7Colores: &f&&#RRGGBB &7y &f&c &7normales",
                "&7La línea con %keys% va en la action bar", "&7de cada jugador al acercarse."));
        set(10, Items.make(h.enabled ? Material.LIME_DYE : Material.GRAY_DYE, "&b&lHolograma: " + (h.enabled ? "&aActivado" : "&cDesactivado"), "", "&eClic para alternar"), e -> {
            h.enabled = !h.enabled;
            plugin.holograms().save(crate.id, h);
            redraw();
        });
        set(11, Items.make(Material.LADDER, "&b&lAltura: &f" + String.format(Locale.US, "%.1f", h.height), "&eClic izq: +0.1", "&eClic der: -0.1", "&eShift: &f±0.5"), e -> {
            double step = e.isShiftClick() ? 0.5 : 0.1;
            h.height = Math.max(0.5, Math.min(8, h.height + (e.isRightClick() ? -step : step)));
            plugin.holograms().save(crate.id, h);
            redraw();
        });
        set(12, Items.make(Material.LIME_DYE, "&a&lAñadir línea", "&eClic para añadir al final"), e ->
                g.askText(viewer, "Escribe la nueva línea (admite colores y placeholders):", s -> {
                    h.lines.add(s);
                    plugin.holograms().save(crate.id, h);
                    again();
                }, this::again));
        set(13, Items.make(Material.RED_DYE, "&c&lEliminar última línea", "&eClic para eliminar"), e -> {
            if (!h.lines.isEmpty()) {
                h.lines.remove(h.lines.size() - 1);
                plugin.holograms().save(crate.id, h);
            }
            redraw();
        });
        set(14, Items.make(Material.REDSTONE, "&e&lRestablecer al diseño por defecto", "&eClic para restablecer"), e -> {
            plugin.cfg().get("holograms").set("holograms.crates." + crate.id, null);
            plugin.cfg().save("holograms");
            plugin.holograms().refresh(crate);
            redraw();
        });
        for (int i = 0; i < h.lines.size() && i < 21; i++) {
            final int idx = i;
            int slot = 19 + i + (i / 7) * 2;
            set(slot, Items.make(Material.PAPER, "&f" + (i + 1) + ". &r" + h.lines.get(i), "", "&eClic izq: editar", "&eClic der: eliminar", "&eShift + clic izq: subir"), e -> {
                if (e.isShiftClick() && !e.isRightClick()) {
                    if (idx > 0) {
                        String t = h.lines.get(idx);
                        h.lines.set(idx, h.lines.get(idx - 1));
                        h.lines.set(idx - 1, t);
                        plugin.holograms().save(crate.id, h);
                    }
                    redraw();
                } else if (e.isRightClick()) {
                    h.lines.remove(idx);
                    plugin.holograms().save(crate.id, h);
                    redraw();
                } else {
                    g.askText(viewer, "Escribe el nuevo texto de la línea " + (idx + 1) + ":", s -> {
                        h.lines.set(idx, s);
                        plugin.holograms().save(crate.id, h);
                        again();
                    }, this::again);
                }
            });
        }
        set(45, Items.make(Material.BARRIER, "&cVolver"), e -> g.openCrateEdit(viewer, crate));
        brand(49);
    }
}

/** Configuracion general. */
final class GeneralMenu extends Menu {

    private final GuiManager g;

    GeneralMenu(GuiManager g, Player p) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fConfiguración general", 5);
        this.g = g;
    }

    private void toggle(int slot, Material on, String label, String path, String... info) {
        FileConfiguration c = plugin.cfg().get("config");
        boolean v = c.getBoolean(path, false);
        List<String> lore = new ArrayList<>(Arrays.asList(info));
        lore.add("");
        lore.add("&eClic para alternar");
        set(slot, Items.make(v ? on : Material.GRAY_DYE, 1, "&b&l" + label + ": " + (v ? "&aON" : "&cOFF"), lore, v), e -> {
            c.set(path, !c.getBoolean(path, false));
            plugin.cfg().save("config");
            redraw();
        });
    }

    @Override
    protected void build() {
        FileConfiguration c = plugin.cfg().get("config");
        border(Material.BLUE_STAINED_GLASS_PANE);
        toggle(10, Material.TRIPWIRE_HOOK, "Llaves únicas", "security.unique-keys", "&7Cada llave es un item único y se", "&7registra al usarse (no apilable).");
        toggle(11, Material.NAME_TAG, "Ligar llaves personales", "security.bind-personal-keys", "&7Las llaves de /sq start y /sq give", "&7solo las puede usar su dueño.");
        toggle(12, Material.CHEST, "Bloquear crate al abrir", "security.lock-crate-while-opening", "&7Evita aperturas simultáneas.");
        set(13, Items.make(Material.HOPPER, "&b&lInventario lleno: &f" + c.getString("security.inventory-full", "pending"), "&7pending / drop", "", "&eClic para alternar"), e -> {
            c.set("security.inventory-full", c.getString("security.inventory-full", "pending").equalsIgnoreCase("pending") ? "drop" : "pending");
            plugin.cfg().save("config");
            redraw();
        });
        toggle(14, Material.OAK_SIGN, "Títulos", "effects.titles");
        toggle(15, Material.DRAGON_BREATH, "Barra de jefe (progreso)", "effects.bossbar");
        toggle(16, Material.FIREWORK_ROCKET, "Fuegos artificiales", "effects.fireworks");
        toggle(19, Material.LIGHTNING_ROD, "Rayos", "effects.lightning");
        toggle(20, Material.POTION, "Pociones al ganar", "effects.potions-on-reward", "&7Efectos según rareza.");
        toggle(21, Material.GLOW_ITEM_FRAME, "Action bar de llaves", "holograms.actionbar-keys", "&7Se aplica al reiniciar el plugin.");
        set(22, Items.make(Material.NAME_TAG, "&b&lProveedor de hologramas: &f" + c.getString("holograms.provider", "AUTO"), "&7AUTO / BUILTIN / DECENT", "", "&eClic para cambiar"), e -> {
            String cur = c.getString("holograms.provider", "AUTO").toUpperCase();
            c.set("holograms.provider", cur.equals("AUTO") ? "BUILTIN" : cur.equals("BUILTIN") ? "DECENT" : "AUTO");
            plugin.cfg().save("config");
            plugin.holograms().refreshAll();
            redraw();
        });
        set(23, Items.make(Material.SNOWBALL, "&b&lMáx. partículas por tick: &f" + c.getInt("limits.max-particles-per-tick", 1800), "&7Protege contra lag.", "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Máximo de partículas por tick (100-10000):", 100, 10000, v -> {
                    c.set("limits.max-particles-per-tick", (int) Math.round(v));
                    plugin.cfg().save("config");
                    com.squacks.crates.fx.Fx.setMaxBudget((int) Math.round(v));
                    g.openGeneral(viewer);
                }, () -> g.openGeneral(viewer)));
        set(24, Items.make(Material.CHEST, "&b&lCrate de /sq start: &f" + c.getString("general.start.crate", "comun"), "&eClic para elegir"), e ->
                g.pickCrate(viewer, "&b&lSQUACKS &8» &fCrate de /sq start", cr -> {
                    c.set("general.start.crate", cr.id);
                    plugin.cfg().save("config");
                    g.openGeneral(viewer);
                }));
        set(25, Items.make(Material.GOLD_INGOT, "&b&lCantidad de /sq start: &f" + c.getInt("general.start.amount", 1), "&eClic para editar"), e ->
                g.askNumber(viewer, "Cantidad de llaves de /sq start (1-64):", 1, 64, v -> {
                    c.set("general.start.amount", (int) Math.round(v));
                    plugin.cfg().save("config");
                    g.openGeneral(viewer);
                }, () -> g.openGeneral(viewer)));
        set(28, Items.make(plugin.net() != null && plugin.net().isConnected() ? Material.LIME_DYE : Material.GRAY_DYE,
                "&b&lRed (Redis): " + (c.getBoolean("network.enabled", false) ? "&aActivada" : "&cDesactivada"),
                "&7Estado: " + (plugin.net() != null && plugin.net().isConnected() ? "&aConectada" : "&cDesconectada"),
                "&7Servidor: &f" + c.getString("network.server-name", "survival"),
                "&7Host y puerto se editan en config.yml", "", "&eClic para alternar y reconectar"), e -> {
            c.set("network.enabled", !c.getBoolean("network.enabled", false));
            plugin.cfg().save("config");
            plugin.restartNetwork();
            redraw();
        });
        set(36, Items.make(Material.BARRIER, "&cVolver"), e -> g.openMain(viewer));
        brand(40);
    }
}

/** Estadisticas. */
final class StatsMenu extends Menu {

    private final GuiManager g;

    StatsMenu(GuiManager g, Player p) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fEstadísticas", 4);
        this.g = g;
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        set(10, Items.make(Material.CHEST, "&b&lAperturas totales", "&f" + plugin.data().statInt("total-opens")));
        set(11, Items.make(Material.TRIPWIRE_HOOK, "&b&lLlaves entregadas", "&f" + plugin.data().statInt("total-keys")));
        List<String> perCrate = new ArrayList<>();
        for (Crate c : plugin.crates().all()) {
            perCrate.add("&7" + Text.color(c.name) + "&7: &f" + plugin.data().statInt("opens." + c.id));
        }
        set(12, Items.make(Material.ENDER_CHEST, "&b&lAperturas por crate", perCrate));
        List<String> rar = new ArrayList<>();
        for (Rarity r : Rarity.values()) {
            rar.add(r.colored() + "&7: &f" + plugin.data().statInt("rarities." + r.name()));
        }
        set(13, Items.make(Material.NETHER_STAR, "&b&lPremios por rareza", rar));
        List<String> top = new ArrayList<>();
        int i = 1;
        for (String[] row : plugin.data().topPlayers(8)) {
            top.add("&7" + i++ + ". &f" + row[0] + " &8- &b" + row[1]);
        }
        if (top.isEmpty()) {
            top.add("&7Sin datos todavía");
        }
        set(14, Items.make(Material.PLAYER_HEAD, "&b&lTop jugadores", top));
        set(27, Items.make(Material.BARRIER, "&cVolver"), e -> g.openMain(viewer));
        brand(31);
    }
}
