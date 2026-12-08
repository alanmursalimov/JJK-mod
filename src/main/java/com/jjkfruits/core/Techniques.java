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

    private Techniques() {
    }

    public static <T extends Technique> T register(T technique) {
        if (BY_ID.containsKey(technique.id)) {
            throw new IllegalStateException("Duplicate technique id " + technique.id);
        }
        BY_ID.put(technique.id, technique);
        return technique;
    }

    public static @Nullable Technique get(String id) {
        return BY_ID.get(id);
    }

    public static List<Technique> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    /** Techniques the player can cycle through, Gojo first, then Sukuna, then shared. */
    public static List<Technique> cycleFor(CursedData data) {
        List<Technique> out = new ArrayList<>();
        for (Sorcerer s : new Sorcerer[] {Sorcerer.GOJO, Sorcerer.SUKUNA, Sorcerer.SHARED}) {
            if (!data.has(s)) {
                continue;
            }
            for (Technique t : BY_ID.values()) {
                if (t.owner == s && t.inCycle()) {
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
