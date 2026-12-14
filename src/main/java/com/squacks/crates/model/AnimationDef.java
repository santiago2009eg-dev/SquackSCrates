package com.squacks.crates.model;

/** Definicion de una animacion de apertura (animations.yml). */
public class AnimationDef {

    public static final String[] TYPES = {"ROULETTE", "SPINNER", "ENERGY", "ASCEND", "BEAMS", "EXPLOSION", "SHOWCASE", "MYTHIC"};

    public final String id;
    public String type = "ROULETTE";
    public int duration = 100;
    public double speed = 1.0;
    public boolean skippable = true;
    public String title = "&b&lSQUACKS";
    public String subtitle = "&fAbriendo %crate%";
    public String revealTitle = "%reward%";
    public String revealSubtitle = "%rarity%";
    public String guiTitle = "&b&lSQUACKS &8» &fAnimación";
    public ParticleSpec particles = new ParticleSpec();

    public AnimationDef(String id) {
        this.id = id;
    }
}
