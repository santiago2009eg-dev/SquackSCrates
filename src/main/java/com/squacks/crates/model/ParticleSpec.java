package com.squacks.crates.model;

import org.bukkit.configuration.ConfigurationSection;

/** Configuracion de un efecto de particulas. */
public class ParticleSpec {

    public static final String[] STYLES = {"CIRCLE", "HELIX", "SPHERE", "RINGS", "TORNADO", "STAR", "RAIN", "DOME", "VORTEX", "BURST", "BEAM"};

    public boolean enabled = true;
    public String type = "END_ROD";
    public String style = "CIRCLE";
    public int count = 12;
    public double speed = 0.0;
    public double radius = 1.0;
    public double height = 2.0;
    public int frequency = 2;
    public String color = "#00C8FF";

    public ParticleSpec copy() {
        ParticleSpec p = new ParticleSpec();
        p.enabled = enabled;
        p.type = type;
        p.style = style;
        p.count = count;
        p.speed = speed;
        p.radius = radius;
        p.height = height;
        p.frequency = frequency;
        p.color = color;
        return p;
    }

    public static ParticleSpec load(ConfigurationSection s, ParticleSpec def) {
        ParticleSpec p = def == null ? new ParticleSpec() : def.copy();
        if (s == null) {
            return p;
        }
        p.enabled = s.getBoolean("enabled", p.enabled);
        p.type = s.getString("particle", p.type);
        p.style = s.getString("style", p.style);
        p.count = Math.max(1, Math.min(200, s.getInt("count", p.count)));
        p.speed = s.getDouble("speed", p.speed);
        p.radius = Math.max(0.1, Math.min(12, s.getDouble("radius", p.radius)));
        p.height = Math.max(0.1, Math.min(20, s.getDouble("height", p.height)));
        p.frequency = Math.max(1, Math.min(100, s.getInt("frequency", p.frequency)));
        p.color = s.getString("color", p.color);
        return p;
    }

    public void save(ConfigurationSection s) {
        s.set("enabled", enabled);
        s.set("particle", type);
        s.set("style", style);
        s.set("count", count);
        s.set("speed", speed);
        s.set("radius", radius);
        s.set("height", height);
        s.set("frequency", frequency);
        s.set("color", color);
    }
}
