package com.jjkfruits.core;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * One cursed technique. Instances are registered in {@link Techniques} during mod construction (common side,
 * so the client knows names and owners for the HUD). {@link #activate} runs on the server only.
 */
public abstract class Technique {
    public final String id;
    public final Sorcerer owner;

    protected Technique(String id, Sorcerer owner) {
        this.id = id;
        this.owner = owner;
    }

    /** Lang key: technique.jjkfruits.&lt;id&gt; */
    public Component name() {
        return Component.translatable("technique.jjkfruits." + this.id);
    }

    /** Base cursed energy cost (before Six Eyes etc. multipliers). Toggles return the cost to switch on. */
    public float cost(ServerPlayer player, CursedData data) {
        return 0.0F;
    }

    /** Cooldown in ticks, applied after a successful activation. */
    public int cooldown(ServerPlayer player, CursedData data) {
        return 0;
    }

    /** Domain expansions are not in the normal cycle; they are cast with the domain key. */
    public boolean isDomain() {
        return false;
    }

    /** Shown in the cycle list. Return false for techniques that only have their own key. */
    public boolean inCycle() {
        return !isDomain();
    }

    /** For toggles: whether it is currently on (read on both sides from synced data). */
    public boolean isToggledOn(CursedData data) {
        return false;
    }

    /** Toggles skip the cost when switching off. */
    public boolean isToggle() {
        return false;
    }

    /**
     * Runs the technique on the server. Energy and cooldown were already checked (not yet spent).
     * Return true when it actually happened: then the cost is spent and the cooldown starts.
     */
    public abstract boolean activate(ServerPlayer player, CursedData data);
}
