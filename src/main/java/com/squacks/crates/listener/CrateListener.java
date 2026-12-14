package com.squacks.crates.listener;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.manager.KeyManager;
import com.squacks.crates.manager.Msg;
import com.squacks.crates.model.Crate;
import com.squacks.crates.util.Text;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Interaccion fisica con las crates: abrir con llave, vista previa, proteccion. */
public class CrateListener implements Listener {

    private final SquackSCrates plugin;

    public CrateListener(SquackSCrates plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        if (e.getClickedBlock() == null) {
            return;
        }
        Crate crate = plugin.crates().at(e.getClickedBlock().getLocation());
        if (crate == null) {
            return;
        }
        Player p = e.getPlayer();
        e.setCancelled(true);
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setUseItemInHand(Event.Result.DENY);

        if (a == Action.LEFT_CLICK_BLOCK) {
            // Un administrador agachado puede romper/editar con clic izquierdo sin abrir la vista previa
            if (!p.hasPermission("squackscrates.preview")) {
                Msg.send(p, "no-permission");
                return;
            }
            plugin.sounds().play(p, crate, "interact");
            plugin.gui().openPreview(p, crate, 0);
            return;
        }

        // ----- clic derecho: abrir -----
        if (!crate.enabled) {
            Msg.send(p, "crate-disabled");
            plugin.sounds().play(p, "error");
            return;
        }
        if (!p.hasPermission(plugin.cfg().get("permissions").getString("open", "squackscrates.open"))) {
            Msg.send(p, "no-permission");
            return;
        }
        if (plugin.anims().isOpening(p)) {
            Msg.send(p, "crate-already-opening");
            return;
        }
        boolean lock = plugin.cfg().get("config").getBoolean("security.lock-crate-while-opening", true);
        if (lock && plugin.anims().isBusy(crate)) {
            Msg.send(p, "crate-busy");
            return;
        }
        if (plugin.rewards().list(crate.id).isEmpty()) {
            Msg.send(p, "crate-no-rewards");
            return;
        }
        plugin.sounds().play(p, crate, "interact");

        ItemStack held = p.getInventory().getItemInMainHand();
        KeyManager.Result res = plugin.keys().check(p, held, crate);
        switch (res) {
            case OK:
                break;
            case NOT_KEY:
                p.sendMessage(Msg.get("key-needed", "%key%", plugin.keys().displayName(crate.keyId)));
                plugin.sounds().play(p, "error");
                return;
            case WRONG_KEY:
                Msg.send(p, "key-wrong");
                plugin.sounds().play(p, "error");
                return;
            case USED:
                Msg.send(p, "key-used");
                plugin.sounds().play(p, "error");
                return;
            case NOT_OWNER:
                Msg.send(p, "key-not-owner");
                plugin.sounds().play(p, "error");
                return;
            default:
                Msg.send(p, "key-invalid");
                plugin.sounds().play(p, "error");
                plugin.getLogger().warning(p.getName() + " intento usar una llave invalida/falsificada en " + crate.id);
                return;
        }

        // Consumir la llave y arrancar. Si no se puede arrancar, la llave se devuelve.
        ItemStack backup = held.clone();
        backup.setAmount(1);
        if (!plugin.keys().consume(p)) {
            Msg.send(p, "key-invalid");
            return;
        }
        boolean started = plugin.anims().start(p, crate);
        if (!started) {
            p.getInventory().addItem(backup).values().forEach(o -> p.getWorld().dropItem(p.getLocation(), o));
            Msg.send(p, "crate-no-rewards");
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking() && plugin.anims().isOpening(e.getPlayer())) {
            plugin.anims().skip(e.getPlayer());
        }
    }

    // ---------------- proteccion ----------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) {
        Crate c = plugin.crates().at(e.getBlock().getLocation());
        if (c == null) {
            return;
        }
        if (!e.getPlayer().hasPermission("squackscrates.admin")) {
            e.setCancelled(true);
            Msg.send(e.getPlayer(), "no-permission");
        } else if (!e.getPlayer().isSneaking()) {
            e.setCancelled(true);
            Msg.plain(e.getPlayer(), "&7Agachate para romper el bloque de la crate &f" + c.id + "&7. Usa &f/sq delete " + c.id + " &7para eliminarla.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.crates().at(b.getLocation()) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.crates().at(b.getLocation()) != null);
    }

    /** Las llaves no se pueden colocar como bloques (p. ej. gancho de cuerda). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.keys().looksLikeKey(e.getItemInHand())) {
            e.setCancelled(true);
        }
    }

    // ---------------- item de presentacion de la animacion ----------------

    private boolean isAnimItem(Entity en) {
        return en.getPersistentDataContainer().has(plugin.anims().animKey(), PersistentDataType.BYTE);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (isAnimItem(e.getItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent e) {
        if (isAnimItem(e.getItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMerge(ItemMergeEvent e) {
        if (isAnimItem(e.getEntity()) || isAnimItem(e.getTarget())) {
            e.setCancelled(true);
        }
    }

    static String strip(String s) {
        return Text.strip(s);
    }
}
