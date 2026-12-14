package com.squacks.crates.gui;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Base de todos los menus. Los clics siempre se cancelan; solo se ejecutan las acciones registradas. */
public abstract class Menu implements InventoryHolder {

    protected final SquackSCrates plugin;
    protected final Player viewer;
    protected Inventory inv;
    private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();
    private final int size;
    private final String title;

    protected Menu(SquackSCrates plugin, Player viewer, String title, int rows) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.size = rows * 9;
        this.title = title;
        this.inv = Bukkit.createInventory(this, size, Text.color(title));
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    /** Dibuja el contenido del menu. */
    protected abstract void build();

    public void open() {
        redraw();
        viewer.openInventory(inv);
    }

    public void redraw() {
        inv.clear();
        actions.clear();
        build();
    }

    protected void set(int slot, ItemStack it, Consumer<InventoryClickEvent> action) {
        if (slot < 0 || slot >= size) {
            return;
        }
        inv.setItem(slot, it);
        if (action != null) {
            actions.put(slot, action);
        }
    }

    protected void set(int slot, ItemStack it) {
        set(slot, it, null);
    }

    protected void fill(Material m) {
        ItemStack pane = Items.make(m, " ");
        for (int i = 0; i < size; i++) {
            inv.setItem(i, pane);
        }
    }

    protected void border(Material m) {
        ItemStack pane = Items.make(m, " ");
        int rows = size / 9;
        for (int i = 0; i < size; i++) {
            int r = i / 9;
            int c = i % 9;
            if (r == 0 || r == rows - 1 || c == 0 || c == 8) {
                inv.setItem(i, pane);
            }
        }
    }

    /** Marca SQUACKS STUDIO en el centro inferior. */
    protected void brand(int slot) {
        inv.setItem(slot, Items.make(Material.NETHER_STAR, "<gradient:#00C6FF:#FFD700>&lSQUACKS STUDIO</gradient>",
                "&7SquackSCrates"));
    }

    protected int size() {
        return size;
    }

    public void click(InventoryClickEvent e) {
        e.setCancelled(true);
        if (e.getClickedInventory() == null || !e.getClickedInventory().equals(inv)) {
            onBottomClick(e);
            return;
        }
        Consumer<InventoryClickEvent> a = actions.get(e.getSlot());
        if (a != null) {
            plugin.sounds().play(viewer, "gui-click");
            try {
                a.accept(e);
            } catch (Exception ex) {
                plugin.getLogger().warning("Error en menu '" + title + "': " + ex);
                ex.printStackTrace();
            }
        }
    }

    /** Clic en el inventario del jugador (parte inferior). */
    protected void onBottomClick(InventoryClickEvent e) {
        // por defecto no hace nada
    }

    public void onClose(InventoryCloseEvent e) {
        // por defecto no hace nada
    }
}
