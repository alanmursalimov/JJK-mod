package com.jjkfruits.sukuna.boss;

/**
 * How strong the king is with this many fingers (1 to {@link #FINGERS}): a warm-up at the first, brutal at the last.
 * New attacks come one by one, so every few fights he does something the player has not seen yet.
 */
public record FingerStrength(int finger) {
    public static final int FINGERS = 20;
    public static final int WEB_AT = 4;
    public static final int PHASE2_AT = 6;
    public static final int DASH_AT = 8;
    public static final int FUGA_AT = 11;
    public static final int COMBO_AT = 13;
    public static final int DOMAIN_AT = 15;
    public static final int WORLD_SLASH_AT = 18;

    /** 0 at the first finger, 1 at the last. */
    private float grown() {
        return Math.clamp((this.finger - 1) / (FINGERS - 1.0F), 0.0F, 1.0F);
    }

    /** 30 at the first finger, about 160 halfway, 400 at the last. */
    public double health() {
        return 30.0 + 370.0 * Math.pow(grown(), 1.4);
    }

    /** Factor for all his damage: 0.45 to 1.35. */
    public float damage() {
        return 0.45F + 0.9F * grown();
    }

    /** Ticks between two attacks: 70 down to 16. */
    public int pause() {
        return Math.round(70.0F - 54.0F * grown());
    }

    /** Chance to attack again without a pause. */
    public float combo() {
        return this.finger < COMBO_AT ? 0.0F : 0.2F + 0.05F * (this.finger - COMBO_AT);
    }

    public double speed() {
        return 0.24 + 0.1 * grown();
    }

    public double armor() {
        return 12.0 * grown();
    }

    public double knockbackResistance() {
        return 0.3 + 0.6 * grown();
    }

    public double size() {
        return 0.85 + 0.25 * grown();
    }

    /** How often he opens Malevolent Shrine in one fight. */
    public int domains() {
        return this.finger >= FINGERS ? 2 : this.finger >= DOMAIN_AT ? 1 : 0;
    }
}
