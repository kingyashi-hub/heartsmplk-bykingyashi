package com.kingyashi.heartsmplkbykingyashi;

import java.util.Locale;

public enum Heart {
    AIR("Wind Dash", "Updraft", "No fall damage"),
    DIAMOND("Crystal Guard", "Shard Burst", "Resistance"),
    STRENGTH("Titan Rage", "Ground Slam", "Strength"),
    FIRE("Flame Wave", "Blazing Rush", "Fire resistance"),
    CREEPER("Blast Pulse", "Primed Leap", "Takes half explosion damage"),
    ENDER("Blink", "Void Grasp", "No ender pearl damage"),
    ICE("Frost Nova", "Glacial Shield", "No freeze damage"),
    LIGHTNING("Thunder Strike", "Static Surge", "Speed, no lightning damage"),
    VAMPIRE("Blood Drain", "Night Hunt", "Heals on damage dealt"),
    NATURE("Bloom", "Entangle", "Regeneration"),
    SHADOW("Shadow Step", "Darkness Veil", "Invisible while sneaking"),
    INFERNO("Inferno Blast", "Magma Rage", "Fire resistance"),
    ABYSS("Tidal Wave", "Abyss Prison", "Water breathing"),
    SOUL("Soul Drain", "Soul Storm", "Temporary regeneration"),
    ARCANE("Arcane Missile", "Rune Explosion", "Temporary speed"),
    VOID("Void Rift", "Dimensional Collapse", "Temporary resistance");

    public net.minecraft.ChatFormatting color() {
        return switch (this) {
            case AIR -> net.minecraft.ChatFormatting.WHITE;
            case DIAMOND -> net.minecraft.ChatFormatting.AQUA;
            case STRENGTH -> net.minecraft.ChatFormatting.DARK_RED;
            case FIRE -> net.minecraft.ChatFormatting.GOLD;
            case CREEPER -> net.minecraft.ChatFormatting.GREEN;
            case ENDER -> net.minecraft.ChatFormatting.DARK_PURPLE;
            case ICE -> net.minecraft.ChatFormatting.DARK_AQUA;
            case LIGHTNING -> net.minecraft.ChatFormatting.YELLOW;
            case VAMPIRE -> net.minecraft.ChatFormatting.RED;
            case NATURE -> net.minecraft.ChatFormatting.DARK_GREEN;
            case SHADOW -> net.minecraft.ChatFormatting.DARK_GRAY;
            case INFERNO -> net.minecraft.ChatFormatting.RED;
            case ABYSS -> net.minecraft.ChatFormatting.BLUE;
            case SOUL -> net.minecraft.ChatFormatting.DARK_AQUA;
            case ARCANE -> net.minecraft.ChatFormatting.LIGHT_PURPLE;
            case VOID -> net.minecraft.ChatFormatting.DARK_PURPLE;
        };
    }

    public final String first, second, passive;

    Heart(String first, String second, String passive) {
        this.first = first;
        this.second = second;
        this.passive = passive;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public String title() { return name().charAt(0) + id().substring(1) + " Heart"; }

    public boolean boss() { return ordinal() >= INFERNO.ordinal(); }

    public static Heart byId(String id) {
        for (Heart h : values()) if (h.id().equals(id)) return h;
        return null;
    }
}
