package com.squacks.crates.gui;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.Reward;
import com.squacks.crates.model.SoundSpec;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Lista de recompensas de una crate con "anadir objeto desde el inventario". */
final class RewardsMenu extends Menu {

    private final GuiManager g;
    private final Crate crate;
    private int page;

    RewardsMenu(GuiManager g, Player p, Crate crate, int page) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fRecompensas: &b" + crate.id, 6);
        this.g = g;
        this.crate = crate;
        this.page = page;
    }

    private void addItem(ItemStack src) {
        if (src == null || src.getType().isAir()) {
            Msg.send(viewer, "gui-no-item");
            return;
        }
        Reward r = plugin.rewards().add(crate.id, src);
        Msg.send(viewer, "gui-reward-added");
        g.openRewardEdit(viewer, crate, r);
    }

    @Override
    protected void build() {
        List<Reward> all = plugin.rewards().list(crate.id);
        int per = 45;
        int pages = Math.max(1, (all.size() + per - 1) / per);
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < per; i++) {
            int idx = page * per + i;
            if (idx >= all.size()) {
                break;
            }
            Reward r = all.get(idx);
            List<String> extra = new ArrayList<>();
            extra.add("");
            extra.add("&7ID: &f" + r.id);
            extra.add("&7Peso: &f" + r.weight + " &8(real: &b" + Text.pct(plugin.rewards().percent(crate.id, r)) + "&8)");
            extra.add("&7Rareza: " + r.rarity.colored());
            extra.add("&7Comandos: &f" + r.commands.size() + (r.giveItem ? "" : " &d(solo comandos)"));
            extra.add("");
            extra.add("&eClic: &feditar");
            extra.add("&eShift + clic derecho: &feliminar");
            set(i, Items.withLore(r.item, extra), e -> {
                if (e.getClick() == ClickType.SHIFT_RIGHT) {
                    plugin.rewards().remove(crate.id, r.id);
                    Msg.send(viewer, "gui-reward-removed");
                    redraw();
                } else {
                    g.openRewardEdit(viewer, crate, r);
                }
            });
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
        set(46, Items.make(Material.BARRIER, "&cVolver"), e -> g.openCrateEdit(viewer, crate));
        set(47, Items.make(Material.HOPPER, "&a&lAñadir objeto de la mano",
                "&7Agrega el objeto que llevas en la mano", "&7con nombre, lore, encantamientos,", "&7atributos y datos personalizados.", "", "&eClic para añadir"),
                e -> addItem(viewer.getInventory().getItemInMainHand()));
        set(48, Items.glow(Items.make(Material.CHEST, "&a&lAñadir desde el inventario",
                "&7Haz &eShift + clic &7sobre cualquier objeto", "&7de TU inventario (abajo) para añadirlo.", "",
                "&7También puedes soltar aquí un objeto", "&7que lleves en el cursor.")), e -> {
            ItemStack cur = e.getCursor();
            if (cur != null && !cur.getType().isAir()) {
                addItem(cur.clone());
            }
        });
        List<String> problems = plugin.rewards().validate(crate.id);
        List<String> info = new ArrayList<>();
        info.add("&7Recompensas: &f" + all.size());
        info.add("&7Suma de pesos: &f" + plugin.rewards().totalWeight(crate.id));
        info.add("&7Las probabilidades mostradas son las reales");
        info.add("&7(peso / suma de pesos).");
        for (String pr : problems) {
            info.add("&c⚠ " + pr);
        }
        set(50, Items.make(problems.isEmpty() ? Material.LIME_DYE : Material.RED_DYE, "&b&lValidación", info));
        set(49, Items.make(Material.PAPER, "&fPágina &b" + (page + 1) + "&7/&b" + pages));
        set(51, Items.make(Material.ENDER_EYE, "&b&lVista previa", "&eClic para abrir"), e -> g.openPreview(viewer, crate, 0));
        if (page < pages - 1) {
            set(53, Items.make(Material.ARROW, "&eSiguiente »"), e -> {
                page++;
                redraw();
            });
        }
    }

    @Override
    protected void onBottomClick(InventoryClickEvent e) {
        if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT) {
            ItemStack it = e.getCurrentItem();
            if (it != null && !it.getType().isAir()) {
                addItem(it.clone());
            }
        }
    }
}

/** Editor de una recompensa. */
final class RewardEditMenu extends Menu {

    private final GuiManager g;
    private final Crate crate;
    private final Reward r;

    RewardEditMenu(GuiManager g, Player p, Crate crate, Reward r) {
        super(g.plugin, p, "&b&lSQUACKS &8» &fEditar recompensa &b" + r.id, 5);
        this.g = g;
        this.crate = crate;
        this.r = r;
    }

    private void again() {
        g.openRewardEdit(viewer, crate, r);
    }

    private void saved() {
        plugin.rewards().save(crate.id);
        Msg.send(viewer, "gui-saved");
    }

    @Override
    protected void build() {
        border(Material.BLUE_STAINED_GLASS_PANE);
        set(4, Items.withLore(r.item, Arrays.asList("", "&7Probabilidad real: &b" + Text.pct(plugin.rewards().percent(crate.id, r)))));
        set(10, Items.make(Material.CHEST, "&b&lCambiar cantidad", "&7Actual: &f" + r.item.getAmount(), "", "&eClic para editar"), e ->
                g.askNumber(viewer, "Escribe la nueva cantidad (1-" + Math.max(1, r.item.getMaxStackSize()) + "):", 1, Math.max(1, r.item.getMaxStackSize()), v -> {
                    r.item.setAmount((int) Math.round(v));
                    saved();
                    again();
                }, this::again));
        set(11, Items.make(Material.GOLD_NUGGET, "&b&lModificar probabilidad",
                "&7Peso: &f" + r.weight, "&7Real: &b" + Text.pct(plugin.rewards().percent(crate.id, r)),
                "&7La probabilidad es peso / suma de pesos.", "", "&eClic para editar el peso"), e ->
                g.askNumber(viewer, "Escribe el nuevo peso (ej: 25). Mayor peso = mas probable:", 0.0001, 1000000, v -> {
                    r.weight = v;
                    saved();
                    again();
                }, this::again));
        set(12, Items.make(Material.DIAMOND, "&b&lCambiar rareza", "&7Actual: " + r.rarity.colored(), "", "&eClic izq/der: cambiar"), e -> {
            r.rarity = e.isRightClick() ? r.rarity.prev() : r.rarity.next();
            saved();
            redraw();
        });
        List<String> cmdLore = new ArrayList<>();
        cmdLore.add("&7%player% = jugador");
        cmdLore.add("");
        for (String c : r.commands) {
            cmdLore.add("&8- &f" + c);
        }
        cmdLore.add("");
        cmdLore.add("&eClic izq: &fañadir comando");
        cmdLore.add("&eClic der: &feliminar el último");
        set(13, Items.make(Material.COMMAND_BLOCK, "&b&lConfigurar comandos", cmdLore), e -> {
            if (e.isRightClick()) {
                if (!r.commands.isEmpty()) {
                    r.commands.remove(r.commands.size() - 1);
                    saved();
                }
                redraw();
            } else {
                g.askText(viewer, "Escribe el comando (sin /). Usa %player%. Ej: eco give %player% 1000", s -> {
                    r.commands.add(s.startsWith("/") ? s.substring(1) : s);
                    saved();
                    again();
                }, this::again);
            }
        });
        set(14, Items.make(Material.WRITABLE_BOOK, "&b&lConfigurar mensaje", "&7Actual: &f" + (r.message == null || r.message.isEmpty() ? "(por defecto)" : r.message),
                "", "&eClic: editar &7| Escribe &fninguno &7para borrar"), e ->
                g.askText(viewer, "Escribe el mensaje al ganar (%player%, %reward%) o 'ninguno':", s -> {
                    r.message = s.equalsIgnoreCase("ninguno") ? "" : s;
                    saved();
                    again();
                }, this::again));
        set(15, Items.make(Material.NOTE_BLOCK, "&b&lSonido especial", "&7Actual: &f" + (r.sound == null ? "(ninguno)" : r.sound.key),
                "", "&eClic izq: elegir &7| &eClic der: quitar"), e -> {
            if (e.isRightClick()) {
                r.sound = null;
                saved();
                redraw();
                return;
            }
            Pickers.sound(g, viewer, key -> {
                r.sound = new SoundSpec(key, 1f, 1f);
                saved();
                again();
            }, this::again);
        });
        set(16, Items.make(r.giveItem ? Material.LIME_DYE : Material.GRAY_DYE, "&b&lEntregar el objeto: " + (r.giveItem ? "&aSí" : "&cNo (solo comandos)"),
                "", "&eClic para alternar"), e -> {
            r.giveItem = !r.giveItem;
            saved();
            redraw();
        });
        String bc = r.broadcast == null ? "&7Según rareza (" + (r.rarity.broadcast() ? "&aSí" : "&cNo") + "&7)" : (r.broadcast ? "&aSí" : "&cNo");
        set(19, Items.make(Material.BELL, "&b&lAnuncio global", "&7Actual: " + bc, "", "&eClic para alternar"), e -> {
            if (r.broadcast == null) {
                r.broadcast = Boolean.TRUE;
            } else if (r.broadcast) {
                r.broadcast = Boolean.FALSE;
            } else {
                r.broadcast = null;
            }
            saved();
            redraw();
        });
        set(20, Items.make(Material.HOPPER, "&b&lReemplazar objeto", "&7Usa el objeto que llevas en la mano", "&7(conserva probabilidad y rareza).", "", "&eClic para reemplazar"), e -> {
            ItemStack hand = viewer.getInventory().getItemInMainHand();
            if (hand == null || hand.getType().isAir()) {
                Msg.send(viewer, "gui-no-item");
                return;
            }
            r.item = hand.clone();
            saved();
            redraw();
        });
        set(24, Items.make(Material.TNT, "&c&lEliminar recompensa", "", "&eClic para eliminar"), e ->
                g.openConfirm(viewer, "&c&lEliminar " + r.id, GuiManager.lore("&7Se eliminara esta recompensa."), () -> {
                    plugin.rewards().remove(crate.id, r.id);
                    Msg.send(viewer, "gui-reward-removed");
                    g.openRewards(viewer, crate, 0);
                }, this::again));
        set(36, Items.make(Material.BARRIER, "&cVolver"), e -> g.openRewards(viewer, crate, 0));
        brand(40);
    }
}
