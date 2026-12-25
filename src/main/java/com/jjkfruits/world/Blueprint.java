package com.jjkfruits.world;

import java.util.Map;

import net.minecraft.world.phys.Vec3;

/** Draws one building site. Must always draw exactly the same: it is used to generate the site and to repair it. */
public interface Blueprint {
    /** A fresh drawing of the whole site. */
    Canvas draw();

    /** Where visitors arrive, in the canvas' local coordinates (feet position). */
    Vec3 arrival();

    /** The way visitors look on arrival. */
    float arrivalYaw();

    /** Named places where something happens: the middle of a free, flat piece of ground (feet position, local coordinates). */
    Map<String, Vec3> spots();
}
