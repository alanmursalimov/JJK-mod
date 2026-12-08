package com.jjkfruits.summons;

/** Everything a technique can summon. Implemented by the summons package (entities + AI). */
public enum SummonKind {
    /** Megumi: two Divine Dogs (white + black) that hunt the owner's target. */
    DIVINE_DOGS,
    /** Megumi: Nue, a big owl-like bird the owner can ride to fly; shocks enemies below. */
    NUE,
    /** Megumi: Toad, grabs the target with its tongue and pulls it to the owner. */
    TOAD,
    /** Megumi: Max Elephant, heavy, floods/knocks back with a water blast. */
    MAX_ELEPHANT,
    /** Megumi: Round Deer, heals the owner and nearby allies over time. */
    ROUND_DEER,
    /** Megumi: Eight-Handled Sword Divergent Sila Divine General Mahoraga. Adapts to damage types. */
    MAHORAGA,
    /** Yuta: Rika, partial manifestation (fights beside Yuta for a while). */
    RIKA,
    /** Yuta: Rika, full manifestation (huge, stronger, shorter). */
    RIKA_FULL,
    /** Mahito: a transfigured human (Idle Transfiguration). Created through {@link Summons#transfigure}; several may exist at once. */
    TRANSFIGURED_HUMAN
}
