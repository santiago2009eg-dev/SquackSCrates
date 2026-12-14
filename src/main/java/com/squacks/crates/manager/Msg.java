package com.squacks.crates.manager;

import com.squacks.crates.SquackSCrates;
import com.squacks.crates.util.Text;
import org.bukkit.command.CommandSender;

/** Mensajes de messages.yml con prefijo SQUACKS. */
public final class Msg {

    private Msg() {
    }

    public static String prefix() {
        return Text.color(SquackSCrates.get().cfg().get("messages").getString("prefix", "&b&lSQUACKS &8» "));
    }

    /** Mensaje sin prefijo. */
    public static String raw(String key, String... kv) {
        String s = SquackSCrates.get().cfg().get("messages").getString(key, "&c[" + key + "]");
        return Text.color(Text.replace(s, kv));
    }

    /** Mensaje con prefijo. */
    public static String get(String key, String... kv) {
        return prefix() + raw(key, kv);
    }

    public static void send(CommandSender to, String key, String... kv) {
        to.sendMessage(get(key, kv));
    }

    public static void plain(CommandSender to, String text) {
        to.sendMessage(prefix() + Text.color(text));
    }
}
