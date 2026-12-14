package com.squacks.crates.listener;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.anim.AnimationManager;
import com.squacks.crates.gui.Menu;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.InventoryHolder;

/** Proteccion de menus GUI: nadie puede sacar, meter ni arrastrar items. */
public class MenuListener implements Listener {

    private final SquackSCrates plugin;

    public MenuListener(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        InventoryHolder top = e.getView().getTopInventory().getHolder();
        if (top instanceof Menu) {
            ((Menu) top).click(e);
            return;
        }
        if (top instanceof AnimationManager.Holder) {
            e.setCancelled(true);
            AnimationManager.Holder h = (AnimationManager.Holder) top;
            if (e.getClickedInventory() != null && e.getClickedInventory().equals(e.getView().getTopInventory())
                    && h.skipSlot >= 0 && e.getSlot() == h.skipSlot && e.getWhoClicked() instanceof Player) {
                plugin.anims().skip((Player) e.getWhoClicked());
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        InventoryHolder top = e.getView().getTopInventory().getHolder();
        if (top instanceof Menu || top instanceof AnimationManager.Holder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        InventoryHolder top = e.getInventory().getHolder();
        if (top instanceof Menu) {
            ((Menu) top).onClose(e);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent e) {
        if (e.getDestination().getHolder() instanceof Menu || e.getSource().getHolder() instanceof Menu
                || e.getDestination().getHolder() instanceof AnimationManager.Holder
                || e.getSource().getHolder() instanceof AnimationManager.Holder) {
            e.setCancelled(true);
        }
    }
}
