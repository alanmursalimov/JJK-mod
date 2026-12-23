package com.jjkfruits.curse;

/** Danger of a cursed spirit, weakest first. */
public enum CurseGrade {
    FOUR(4), THREE(3), TWO(2), ONE(1), SPECIAL(0);

    public final int number;

    CurseGrade(int number) {
        this.number = number;
    }

    public boolean atLeast(CurseGrade other) {
        return ordinal() >= other.ordinal();
    }
}
