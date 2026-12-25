package com.jjkfruits.boss;

import static com.jjkfruits.boss.Move.*;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

/**
 * Everybody who appears in the tales, as an actor, an ally or an enemy: all are a {@link Duelist}.
 * Lang: role.jjkfruits.&lt;key&gt;; enemies also have speech.jjkfruits.&lt;key&gt;.start_1 and so on.
 * Skin: textures/entity/role/&lt;key&gt;.png.
 */
public enum Role {
    // --- friends (health and power count only when they fight beside the players)
    HARU(0xFFC23D, 200, 7, 0.33, Touch.NONE, COMBO, COMBO, DASH, HEAVY),
    TETSU(0xE08A5A, 300, 8, 0.29, Touch.NONE, HEAVY, COMBO, NOVA),
    BENI(0xF0506A, 220, 7, 0.31, Touch.NONE, NOVA, VOLLEY, COMBO, DASH),
    KOYOMI(0x9FD88A, 180, 7, 0.29, Touch.SLOW, BOLT, VOLLEY, PULL),
    NAGI(0x58B8C8, 220, 8, 0.30, Touch.SLOW, PULL, HEAVY, BEAM, COMBO),
    ROKU(0xB0A890, 260, 9, 0.29, Touch.NONE, HEAVY, SLASHES, DASH),
    SORA(0xA8D0FF, 200, 8, 0.35, Touch.NONE, BLINK, BOLT, DASH, SLASHES),
    YUNO(0xF0D8A0, 60, 0, 0.28, Touch.NONE),

    // --- enemies
    HUSK(0xC8A848, 240, 7, 0.29, Touch.NONE, COMBO, HEAVY, DASH, SUMMON),
    TALLOW(0xFF9A3C, 300, 8, 0.29, Touch.BURN, VOLLEY, RAIN, NOVA, HEAVY),
    SILT(0x7A9A5A, 330, 8, 0.27, Touch.SLOW, PULL, SPIKES, HEAVY, RAIN),
    MOTH_MOTHER(0xC0A0D8, 300, 8, 0.31, Touch.BLEED, SUMMON, VOLLEY, BLINK, NOVA),
    MARROW(0xE8E0C8, 330, 8.5F, 0.29, Touch.BLEED, SPIKES, COMBO, PULL, HEAVY),
    GLASS(0x9FF0E8, 320, 9, 0.32, Touch.BLEED, BEAM, BLINK, SLASHES, BOLT),
    RAILMAN(0x5A78E0, 340, 9, 0.36, Touch.NONE, DASH, DASH, HEAVY, BEAM, COMBO),
    RIME(0xC8ECFF, 350, 9, 0.35, Touch.SLOW, SPIKES, SLASHES, NOVA, BOLT, DASH),
    SQUALL(0xFFF06A, 350, 9, 0.35, Touch.SLOW, BOLT, RAIN, COMBO, BLINK, NOVA),
    SABLE(0xA05070, 360, 9, 0.37, Touch.BLEED, COMBO, COMBO, SLASHES, DASH, BLINK),
    PAPER_EATER(0xE0D0B0, 400, 9.5F, 0.32, Touch.BLEED, VOLLEY, SUMMON, SLASHES, BLINK, PULL),
    /** The last fight: an empty suit of armour that wears the names of others. */
    HOLLOW_KING(0xB04CFF, 520, 10, 0.34, Touch.BLEED, SLASHES, SLASHES, HEAVY, COMBO, BEAM, DASH, NOVA);

    /** What a hit leaves behind. */
    public enum Touch { NONE, BURN, SLOW, BLEED }

    public final int color;
    public final double health;
    /** Damage of a plain blow; big moves do 1.5 times as much. Not above 10: the last fight adds a quarter, and nobody falls at one hit. */
    public final float power;
    public final double speed;
    public final Touch touch;
    /** Twice in the list: used twice as often. */
    public final List<Move> moves;

    Role(int color, double health, float power, double speed, Touch touch, Move... moves) {
        this.color = color;
        this.health = health;
        this.power = power;
        this.speed = speed;
        this.touch = touch;
        this.moves = List.of(moves);
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Can be fought: these have speech lines and a second phase. */
    public boolean isEnemy() {
        return ordinal() >= HUSK.ordinal();
    }

    public static @Nullable Role of(String key) {
        return Arrays.stream(values()).filter(r -> r.key().equals(key)).findFirst().orElse(null);
    }
}
