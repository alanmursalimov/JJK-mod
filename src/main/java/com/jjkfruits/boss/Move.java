package com.jjkfruits.boss;

/**
 * Attacks a {@link Duelist} can know. The action byte of the entity is {@code FIRST + ordinal()}. Timings in ticks,
 * shared by the server and the model: {@code hit} is the moment of the (first) blow, {@code end} the last tick.
 */
public enum Move {
    /** Three quick blows: hits at 8, 16 and 26. */
    COMBO(8, 36),
    /** One big blow from above that shakes the ground. */
    HEAVY(18, 34),
    /** Crouches, then rushes in a straight line from {@code hit} to hit + 12. */
    DASH(14, 36),
    /** One hand forward: a fast piercing shot along a line. */
    BOLT(16, 28),
    /** Arms spread: five to eight slow shots that follow a little, one every 3 ticks from {@code hit} on. */
    VOLLEY(14, 48),
    /** Both hands gather energy, then a broad ray from {@code hit} to hit + 20. */
    BEAM(34, 66),
    /** A hand or foot to the ground: a row of eruptions runs towards the target. */
    SPIKES(16, 44),
    /** An arm raised to the sky: marked circles on the ground are struck 24 ticks later, in three rounds. */
    RAIN(12, 70),
    /** Curls up, then everything around is thrown back. */
    NOVA(26, 44),
    /** Vanishes, appears behind the target ({@code hit} - 6) and strikes. */
    BLINK(16, 30),
    /** One hand open and pulled back: everyone is dragged closer. */
    PULL(12, 34),
    /** Calls two or three curses. */
    SUMMON(20, 36),
    /** Fingers drawn through the air: long crossing cuts, lines on the ground show where, twice. */
    SLASHES(22, 60);

    public static final byte FIRST = 5;

    public final int hit;
    public final int end;

    Move(int hit, int end) {
        this.hit = hit;
        this.end = end;
    }

    public byte action() {
        return (byte) (FIRST + ordinal());
    }

    /** Null for the actions every boss has (idle, dodge, guard, stagger, phase). */
    public static @org.jspecify.annotations.Nullable Move of(int action) {
        return action >= FIRST && action < FIRST + values().length ? values()[action - FIRST] : null;
    }
}
