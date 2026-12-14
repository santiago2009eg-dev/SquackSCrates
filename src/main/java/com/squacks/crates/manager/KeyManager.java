package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.model.Crate;
import com.squacks.crates.model.KeyDef;
import com.squacks.crates.util.Items;
import com.squacks.crates.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Llaves: definiciones (keys.yml), creacion de items firmados, validacion y entrega.
 * Las llaves se identifican por datos persistentes (PDC) + firma HMAC, nunca por nombre o lore.
 */
public class KeyManager {

    public enum Result { OK, NOT_KEY, WRONG_KEY, INVALID, USED, NOT_OWNER }

    public static class KeyInfo {
        public String keyId;
        public String uid;
        public UUID owner;
    }

    private final SquackSCrates plugin;
    private final Map<String, KeyDef> keys = new LinkedHashMap<>();
    private final NamespacedKey kId;
    private final NamespacedKey kSig;
    private final NamespacedKey kUid;
    private final NamespacedKey kOwner;
    private byte[] secret;

    public KeyManager(SquackSCrates plugin) {
        this.plugin = plugin;
        this.kId = new NamespacedKey(plugin, "key_id");
        this.kSig = new NamespacedKey(plugin, "key_sig");
        this.kUid = new NamespacedKey(plugin, "key_uid");
        this.kOwner = new NamespacedKey(plugin, "key_owner");
        initSecret();
        load();
    }

    private void initSecret() {
        FileConfiguration c = plugin.cfg().get("config");
        String s = c.getString("security.secret", "");
        if (s == null || s.length() < 16) {
            byte[] b = new byte[32];
            new SecureRandom().nextBytes(b);
            StringBuilder sb = new StringBuilder();
            for (byte x : b) {
                sb.append(String.format("%02x", x));
            }
            s = sb.toString();
            c.set("security.secret", s);
            plugin.cfg().save("config");
        }
        secret = s.getBytes(StandardCharsets.UTF_8);
    }

    public void load() {
        keys.clear();
        ConfigurationSection root = plugin.cfg().get("keys").getConfigurationSection("keys");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            KeyDef k = new KeyDef(id);
            k.name = s.getString("name", k.name);
            k.material = Items.mat(s.getString("material", "TRIPWIRE_HOOK"), Material.TRIPWIRE_HOOK);
            k.glow = s.getBoolean("glow", true);
            k.lore = new ArrayList<>(s.getStringList("lore"));
            keys.put(id, k);
        }
    }

    public void save(KeyDef k) {
        String p = "keys." + k.id;
        FileConfiguration c = plugin.cfg().get("keys");
        c.set(p + ".name", k.name);
        c.set(p + ".material", k.material.name());
        c.set(p + ".glow", k.glow);
        c.set(p + ".lore", k.lore);
        plugin.cfg().save("keys");
        keys.put(k.id, k);
    }

    public KeyDef get(String id) {
        return id == null ? null : keys.get(id);
    }

    public KeyDef create(String id) {
        KeyDef k = new KeyDef(id);
        save(k);
        return k;
    }

    public void delete(String id) {
        keys.remove(id);
        plugin.cfg().get("keys").set("keys." + id, null);
        plugin.cfg().save("keys");
    }

    public List<KeyDef> all() {
        return new ArrayList<>(keys.values());
    }

    public List<String> ids() {
        return new ArrayList<>(keys.keySet());
    }

    /** Crate asociada a una llave (la primera que la use). */
    public Crate crateOf(String keyId) {
        for (Crate c : plugin.crates().all()) {
            if (keyId.equals(c.keyId)) {
                return c;
            }
        }
        return null;
    }

    public boolean uniqueMode() {
        return plugin.cfg().get("config").getBoolean("security.unique-keys", false);
    }

    // ---------------- firma ----------------

    private String sign(String keyId, String uid, String owner) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] out = mac.doFinal((keyId + "|" + uid + "|" + owner).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) {
                sb.append(String.format("%02x", out[i]));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    // ---------------- items ----------------

    /** Crea un item de llave (1 unidad apilable o con UID unico segun la configuracion). */
    public ItemStack item(String keyId, int amount, UUID owner) {
        KeyDef def = get(keyId);
        if (def == null) {
            return null;
        }
        Crate crate = crateOf(keyId);
        String crateName = crate == null ? keyId : crate.name;
        List<String> lore = new ArrayList<>();
        for (String l : def.lore) {
            lore.add(l.replace("%crate%", crateName));
        }
        boolean unique = uniqueMode();
        ItemStack it = Items.make(def.material, unique ? 1 : amount, def.name, lore, def.glow);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) {
            return it;
        }
        String uid = unique ? UUID.randomUUID().toString() : "";
        String own = owner == null ? "" : owner.toString();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(kId, PersistentDataType.STRING, keyId);
        pdc.set(kSig, PersistentDataType.STRING, sign(keyId, uid, own));
        if (unique) {
            pdc.set(kUid, PersistentDataType.STRING, uid);
        }
        if (owner != null) {
            pdc.set(kOwner, PersistentDataType.STRING, own);
        }
        it.setItemMeta(meta);
        return it;
    }

    /** Lee y valida una llave. Devuelve null si no es una llave autentica. */
    public KeyInfo read(ItemStack it) {
        if (it == null || !it.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = it.getItemMeta();
        if (meta == null) {
            return null;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String id = pdc.get(kId, PersistentDataType.STRING);
        String sig = pdc.get(kSig, PersistentDataType.STRING);
        if (id == null || sig == null) {
            return null;
        }
        String uid = pdc.getOrDefault(kUid, PersistentDataType.STRING, "");
        String own = pdc.getOrDefault(kOwner, PersistentDataType.STRING, "");
        if (!sign(id, uid, own).equals(sig)) {
            return null;
        }
        KeyInfo ki = new KeyInfo();
        ki.keyId = id;
        ki.uid = uid;
        if (!own.isEmpty()) {
            try {
                ki.owner = UUID.fromString(own);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return ki;
    }

    /** Hay datos de llave pero la firma no coincide (llave falsificada o de otro servidor). */
    public boolean looksLikeKey(ItemStack it) {
        if (it == null || !it.hasItemMeta() || it.getItemMeta() == null) {
            return false;
        }
        return it.getItemMeta().getPersistentDataContainer().has(kId, PersistentDataType.STRING);
    }

    public int count(Player p, String keyId) {
        int n = 0;
        for (ItemStack it : p.getInventory().getContents()) {
            KeyInfo ki = read(it);
            if (ki != null && ki.keyId.equals(keyId) && (ki.owner == null || ki.owner.equals(p.getUniqueId()))) {
                n += it.getAmount();
            }
        }
        return n;
    }

    /** Valida la llave en la mano contra la crate. No la consume. */
    public Result check(Player p, ItemStack held, Crate crate) {
        if (held == null || held.getType().isAir() || !looksLikeKey(held)) {
            return Result.NOT_KEY;
        }
        KeyInfo ki = read(held);
        if (ki == null) {
            return Result.INVALID;
        }
        if (!ki.keyId.equals(crate.keyId)) {
            return Result.WRONG_KEY;
        }
        if (ki.owner != null && !ki.owner.equals(p.getUniqueId())) {
            return Result.NOT_OWNER;
        }
        if (!ki.uid.isEmpty() && plugin.data().isUsed(ki.uid)) {
            return Result.USED;
        }
        return Result.OK;
    }

    /** Consume una unidad de la llave de la mano principal (debe haberse validado con check). */
    public boolean consume(Player p) {
        ItemStack held = p.getInventory().getItemInMainHand();
        KeyInfo ki = read(held);
        if (ki == null) {
            return false;
        }
        if (!ki.uid.isEmpty()) {
            plugin.data().markUsed(ki.uid);
        }
        if (held.getAmount() <= 1) {
            p.getInventory().setItemInMainHand(null);
        } else {
            held.setAmount(held.getAmount() - 1);
            p.getInventory().setItemInMainHand(held);
        }
        return true;
    }

    // ---------------- entrega ----------------

    /**
     * Entrega llaves. Lo que no cabe queda pendiente o se suelta, segun la politica.
     * @return cantidad entregada de inmediato
     */
    public int give(Player p, String keyId, int amount, boolean personal, String policy) {
        if (get(keyId) == null || amount <= 0) {
            return 0;
        }
        UUID owner = personal && plugin.cfg().get("config").getBoolean("security.bind-personal-keys", false)
                ? p.getUniqueId() : null;
        int delivered = 0;
        int left = 0;
        int remaining = amount;
        boolean unique = uniqueMode();
        while (remaining > 0) {
            int chunk = unique ? 1 : Math.min(64, remaining);
            ItemStack stack = item(keyId, chunk, owner);
            if (stack == null) {
                break;
            }
            Map<Integer, ItemStack> over = p.getInventory().addItem(stack);
            if (over.isEmpty()) {
                delivered += chunk;
            } else {
                int notFit = 0;
                for (ItemStack o : over.values()) {
                    notFit += o.getAmount();
                }
                delivered += chunk - notFit;
                left += notFit;
            }
            remaining -= chunk;
        }
        if (left > 0) {
            if ("drop".equalsIgnoreCase(policy)) {
                int toDrop = left;
                while (toDrop > 0) {
                    int chunk = unique ? 1 : Math.min(64, toDrop);
                    ItemStack stack = item(keyId, chunk, owner);
                    if (stack != null) {
                        p.getWorld().dropItem(p.getLocation(), stack);
                    }
                    toDrop -= chunk;
                }
                delivered += left;
            } else {
                plugin.data().addPending(p.getUniqueId(), keyId, left);
                p.sendMessage(Msg.get("key-pending", "%amount%", String.valueOf(left)));
            }
        }
        plugin.data().statKeys(keyId, amount);
        return delivered;
    }

    public int give(Player p, String keyId, int amount, boolean personal) {
        return give(p, keyId, amount, personal,
                plugin.cfg().get("config").getString("security.inventory-full", "pending"));
    }

    /** Intenta entregar las llaves pendientes del jugador. */
    public void claimPending(Player p) {
        Map<String, Integer> pend = plugin.data().pending(p.getUniqueId());
        for (Map.Entry<String, Integer> e : pend.entrySet()) {
            String keyId = e.getKey();
            int amount = e.getValue();
            if (get(keyId) == null) {
                plugin.data().setPending(p.getUniqueId(), keyId, 0);
                continue;
            }
            int given = 0;
            int remaining = amount;
            boolean unique = uniqueMode();
            while (remaining > 0) {
                int chunk = unique ? 1 : Math.min(64, remaining);
                ItemStack stack = item(keyId, chunk, null);
                Map<Integer, ItemStack> over = p.getInventory().addItem(stack);
                if (!over.isEmpty()) {
                    int notFit = 0;
                    for (ItemStack o : over.values()) {
                        notFit += o.getAmount();
                    }
                    given += chunk - notFit;
                    break;
                }
                given += chunk;
                remaining -= chunk;
            }
            plugin.data().setPending(p.getUniqueId(), keyId, amount - given);
            if (given > 0) {
                p.sendMessage(Msg.get("key-claimed", "%amount%", String.valueOf(given)));
                plugin.sounds().play(p, "key-receive");
            }
        }
    }

    public String displayName(String keyId) {
        KeyDef k = get(keyId);
        return k == null ? keyId : Text.color(k.name);
    }
}
