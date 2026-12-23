package com.jjkfruits.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/** Registry of all techniques, in registration order (that order is the cycle order). */
public final class Techniques {
    private static final Map<String, Technique> BY_ID = new LinkedHashMap<>();

    /** Lends one technique to a player who does not own its fruit (for example Hakari's jackpot lends Fuga). */
    @FunctionalInterface
    public interface Grant {
        boolean grants(CursedData data, Technique technique);
    }

    /**
     * Lends a sorcerer's whole power (every technique, the domain and the passives such as Infinity or Six Eyes)
     * to a player who does not own that fruit. Read on both sides: base it on synced {@link CursedData} only.
     */
    @FunctionalInterface
    public interface PowerGrant {
        boolean grants(CursedData data, Sorcerer sorcerer);
    }

    private static final List<Grant> GRANTS = new ArrayList<>();
    private static final List<PowerGrant> POWER_GRANTS = new ArrayList<>();

    /** Mastery with every technique and the domain. */
    public static final int MAX_TIER = 3;

    /** Techniques a power has right after its trial. Everything else needs mastery (2), domains need 3. */
    private static final java.util.Set<String> TRIAL_TECHNIQUES = java.util.Set.of(
        "lapse_blue", "blink",
        "dismantle", "cleave",
        "todo_boogie_woogie",
        "nanami_machete_slash",
        "divine_dogs", "toad", "shadow_storage",
        "copy", "mimicry", "copied_fireball", "copied_explosion", "copied_teleport",
        "rough_energy",
        "gavel",
        "ember_insects", "fire_breath",
        "lightning_strike",
        "piercing_blood", "blood_edge",
        "playful_cloud", "weapon_worm", "heavenly_dash",
        "dont_move", "blast_away", "stop",
        "idle_transfiguration",
        "ink_seal", "ink_release", "ink_archive");

    private Techniques() {
    }

    /** Mastery needed for this technique (1-3) by someone who owns its power. */
    public static int tierOf(Technique t) {
        if (t.owner == Sorcerer.SHARED) {
            return 0;
        }
        if (t.isDomain()) {
            return MAX_TIER;
        }
        return TRIAL_TECHNIQUES.contains(t.id) ? 1 : 2;
    }

    /** Highest mastery this power has: 3 with a domain, otherwise 2. */
    public static int maxTier(Sorcerer s) {
        return domainOf(s) != null ? MAX_TIER : 2;
    }

    public static <T extends Technique> T register(T technique) {
        if (BY_ID.containsKey(technique.id)) {
            throw new IllegalStateException("Duplicate technique id " + technique.id);
        }
        BY_ID.put(technique.id, technique);
        return technique;
    }

    /** Register a single-technique grant. Call during mod construction (common side). */
    public static void addGrant(Grant grant) {
        GRANTS.add(grant);
    }

    /** Register a whole-power grant. Call during mod construction (common side). */
    public static void addPowerGrant(PowerGrant grant) {
        POWER_GRANTS.add(grant);
    }

    /** Whether a power grant currently lends this sorcerer's power (not counting a fruit the player owns). */
    public static boolean powerGranted(CursedData data, Sorcerer sorcerer) {
        for (PowerGrant g : POWER_GRANTS) {
            if (g.grants(data, sorcerer)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the player may use this technique: owns its fruit, or borrows it (single grant or whole power). */
    public static boolean canUse(CursedData data, Technique technique) {
        // Toji has no cursed energy (Heavenly Restriction): no Reverse Cursed Technique, no Infusion for him alone
        if (technique.owner == Sorcerer.SHARED && !SharedTechniques.hasCursedEnergy(data)) {
            return false;
        }
        if (technique.owner == Sorcerer.SHARED) {
            // Healing with positive energy is advanced: a sorcerer without a mastered power only knows Infusion.
            return !technique.id.equals("reverse_cursed_technique") || !data.borrowed().isEmpty()
                || data.owned().stream().anyMatch(s -> s != Sorcerer.TOJI && data.tier(s) >= 2);
        }
        if (data.tier(technique.owner) >= tierOf(technique) || powerGranted(data, technique.owner)) {
            return true;
        }
        for (Grant g : GRANTS) {
            if (g.grants(data, technique)) {
                return true;
            }
        }
        return false;
    }

    public static @Nullable Technique get(String id) {
        return BY_ID.get(id);
    }

    public static List<Technique> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    /** Techniques the player can cycle through (owned and borrowed), per fruit in enum order, shared last. */
    public static List<Technique> cycleFor(CursedData data) {
        List<Technique> out = new ArrayList<>();
        for (Sorcerer s : Sorcerer.values()) {
            for (Technique t : BY_ID.values()) {
                if (t.owner == s && t.inCycle() && canUse(data, t)) {
                    out.add(t);
                }
            }
        }
        return out;
    }

    public static @Nullable Technique domainOf(Sorcerer s) {
        for (Technique t : BY_ID.values()) {
            if (t.owner == s && t.isDomain()) {
                return t;
            }
        }
        return null;
    }
}
