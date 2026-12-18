package com.kingyashi.heartsmplkbykingyashi;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** One look for every message the mod sends. */
final class Style {
    static final String BRAND = "heartsmplkbykingyashi";

    static MutableComponent prefix() {
        return Component.literal("\u2764 ").withStyle(ChatFormatting.RED)
                .append(Component.literal(BRAND).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" \u00BB ").withStyle(ChatFormatting.DARK_GRAY));
    }

    static Component msg(String text, ChatFormatting color) {
        return prefix().append(Component.literal(text).withStyle(color));
    }

    static Component msg(String text) {
        return msg(text, ChatFormatting.GRAY);
    }

    static Component title() {
        return Component.literal("\u2764 " + BRAND + " \u2764").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
    }

    /** A lore or tooltip line with no italics. */
    static Component line(String text, ChatFormatting... formats) {
        return Component.literal(text).withStyle(s -> s.withItalic(false)).withStyle(formats);
    }

    static Component rule() {
        return line("\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC\u25AC", ChatFormatting.DARK_GRAY);
    }
}
