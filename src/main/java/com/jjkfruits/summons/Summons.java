package com.jjkfruits.summons;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Public API of the summons package. Technique code (Megumi, Yuta, Mahito) calls only these methods.
 * The summons package (entities, AI, renderers) implements them.
 */
public final class Summons {
    private Summons() {
    }

    /** Summon one kind for the owner. Returns false if it could not be summoned (already out, destroyed shikigami ...). */
    public static boolean summon(ServerPlayer owner, SummonKind kind) {
        return false;
    }

    /** Send back every summon of this kind that belongs to the owner. */
    public static void dismiss(ServerPlayer owner, SummonKind kind) {
    }

    /** Send back all of the owner's summons. */
    public static void dismissAll(ServerPlayer owner) {
    }

    public static boolean isActive(ServerPlayer owner, SummonKind kind) {
        return false;
    }

    /** Mahito's Idle Transfiguration: turn a (non-boss, non-player) mob into a transfigured human that fights for the owner. */
    public static boolean transfigure(ServerPlayer owner, LivingEntity victim) {
        return false;
    }
}
