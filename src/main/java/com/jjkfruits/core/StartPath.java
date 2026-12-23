package com.jjkfruits.core;

/** What the player chose on the start screen. Saved by name: never rename an entry. */
public enum StartPath {
    UNCHOSEN,
    HUMAN,
    SORCERER;

    public static StartPath byName(String name) {
        for (StartPath p : values()) {
            if (p.name().equals(name)) {
                return p;
            }
        }
        return UNCHOSEN;
    }
}
