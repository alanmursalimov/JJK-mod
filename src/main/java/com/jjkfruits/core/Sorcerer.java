package com.jjkfruits.core;

import net.minecraft.ChatFormatting;

/**
 * Which cursed fruit a technique belongs to. SHARED = techniques every fruit owner has.
 * Saved by name: never rename an entry. New characters go before SHARED.
 */
public enum Sorcerer {
    GOJO(0x3FA9FF, ChatFormatting.AQUA),
    SUKUNA(0xE0303A, ChatFormatting.RED),
    TODO(0xC8A25A, ChatFormatting.GOLD),
    NANAMI(0xE8D36A, ChatFormatting.YELLOW),
    MEGUMI(0x3A3F66, ChatFormatting.DARK_BLUE),
    YUTA(0xE6E6F0, ChatFormatting.WHITE),
    HAKARI(0x7CF0A0, ChatFormatting.GREEN),
    HIGURUMA(0xB89B3E, ChatFormatting.GOLD),
    JOGO(0xFF7A1A, ChatFormatting.GOLD),
    KASHIMO(0x6FD8FF, ChatFormatting.AQUA),
    CHOSO(0xA0142A, ChatFormatting.DARK_RED),
    INUMAKI(0xB0A0FF, ChatFormatting.LIGHT_PURPLE),
    TOJI(0x8C8C8C, ChatFormatting.GRAY),
    MAHITO(0x6E8FA8, ChatFormatting.DARK_AQUA),
    /** The Ink Archivist, an original character. */
    MORI(0x4A5BD0, ChatFormatting.BLUE),
    SHARED(0xF2F2F2, ChatFormatting.WHITE);

    public final int color;
    public final ChatFormatting chat;

    Sorcerer(int color, ChatFormatting chat) {
        this.color = color;
        this.chat = chat;
    }

    /** Lower-case name, e.g. "todo" (used in lang keys: title.jjkfruits.&lt;key&gt;). */
    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Has its own fruit (everything but SHARED). */
    public boolean isFruit() {
        return this != SHARED;
    }
}
