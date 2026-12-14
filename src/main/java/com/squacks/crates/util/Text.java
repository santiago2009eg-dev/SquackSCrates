package com.squacks.crates.util;

import net.md_5.bungee.api.ChatColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Utilidades de texto: colores &, HEX (&#RRGGBB, &lt;#RRGGBB&gt;) y degradados. */
public final class Text {

    private static final Pattern GRAD = Pattern.compile(
            "<gradient:(#[0-9a-fA-F]{6}):(#[0-9a-fA-F]{6})>(.*?)</gradient>", Pattern.DOTALL);
    private static final Pattern HEX1 = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern HEX2 = Pattern.compile("<#([0-9a-fA-F]{6})>");

    private Text() {
    }

    public static String color(String s) {
        if (s == null) {
            return "";
        }
        Matcher m = GRAD.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(gradient(m.group(3), m.group(1), m.group(2))));
        }
        m.appendTail(sb);
        s = replaceHex(HEX1, sb.toString());
        s = replaceHex(HEX2, s);
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    public static List<String> color(List<String> list) {
        List<String> out = new ArrayList<>();
        if (list != null) {
            for (String s : list) {
                out.add(color(s));
            }
        }
        return out;
    }

    public static String strip(String s) {
        return ChatColor.stripColor(color(s));
    }

    private static String replaceHex(Pattern p, String s) {
        Matcher m = p.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(ChatColor.of("#" + m.group(1)).toString()));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String gradient(String text, String a, String b) {
        StringBuilder fmt = new StringBuilder();
        StringBuilder vis = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '&' && i + 1 < text.length()) {
                char n = Character.toLowerCase(text.charAt(i + 1));
                if ("lmnok".indexOf(n) >= 0) {
                    fmt.append('§').append(n);
                    i++;
                    continue;
                }
                if ("0123456789abcdefr".indexOf(n) >= 0) {
                    i++;
                    continue;
                }
            }
            vis.append(c);
        }
        int len = vis.length();
        int r1 = Integer.parseInt(a.substring(1, 3), 16);
        int g1 = Integer.parseInt(a.substring(3, 5), 16);
        int b1 = Integer.parseInt(a.substring(5, 7), 16);
        int r2 = Integer.parseInt(b.substring(1, 3), 16);
        int g2 = Integer.parseInt(b.substring(3, 5), 16);
        int b2 = Integer.parseInt(b.substring(5, 7), 16);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < len; i++) {
            double ratio = len <= 1 ? 0 : (double) i / (len - 1);
            int r = (int) Math.round(r1 + (r2 - r1) * ratio);
            int g = (int) Math.round(g1 + (g2 - g1) * ratio);
            int bl = (int) Math.round(b1 + (b2 - b1) * ratio);
            out.append(ChatColor.of(String.format("#%02x%02x%02x", r, g, bl))).append(fmt).append(vis.charAt(i));
        }
        return out.toString();
    }

    /** Estrellas: n llenas (doradas) y el resto vacias. */
    public static String stars(int n) {
        n = Math.max(0, Math.min(5, n));
        StringBuilder sb = new StringBuilder("§6");
        for (int i = 0; i < n; i++) {
            sb.append('★');
        }
        sb.append("§8");
        for (int i = n; i < 5; i++) {
            sb.append('☆');
        }
        return sb.toString();
    }

    public static String starsLabel(int n) {
        switch (n) {
            case 1:
                return "Básica";
            case 2:
                return "Bajo valor";
            case 3:
                return "Intermedia";
            case 4:
                return "Avanzada";
            default:
                return "Premium";
        }
    }

    public static String pct(double v) {
        return String.format(Locale.US, "%.2f%%", v);
    }

    public static String pretty(String enumName) {
        String[] parts = enumName.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    public static String hexOf(String hex, String fallback) {
        if (hex != null && hex.matches("#[0-9a-fA-F]{6}")) {
            return hex;
        }
        return fallback;
    }

    public static String colorTag(String hex) {
        return ChatColor.of(hexOf(hex, "#FFFFFF")).toString();
    }

    public static String replace(String s, String... kv) {
        if (s == null) {
            return "";
        }
        for (int i = 0; i + 1 < kv.length; i += 2) {
            s = s.replace(kv[i], kv[i + 1] == null ? "" : kv[i + 1]);
        }
        return s;
    }

    public static boolean validId(String id) {
        return id != null && id.matches("[a-z0-9_-]{1,24}");
    }
}
