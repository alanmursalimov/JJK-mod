package com.jjkfruits.core;

import net.minecraft.ChatFormatting;

/** Which cursed fruit a technique belongs to. Colors: Gojo = blue, Sukuna = red, shared = white. */
public enum Sorcerer {
    GOJO(0x3FA9FF, ChatFormatting.AQUA),
    SUKUNA(0xE0303A, ChatFormatting.RED),
    SHARED(0xF2F2F2, ChatFormatting.WHITE);

    public final int color;
    public final ChatFormatting chat;

    Sorcerer(int color, ChatFormatting chat) {
        this.color = color;
        this.chat = chat;
    }
}
