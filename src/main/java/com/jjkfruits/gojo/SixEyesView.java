package com.jjkfruits.gojo;

import java.util.UUID;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side Six Eyes state of the local player (common class so the Entity mixin can read it without loading
 * client classes). Updated every client tick by GojoClient; always inactive on a dedicated server.
 */
public final class SixEyesView {
    public static final double RANGE = 48.0;
    public static final int GLOW_COLOR = 0x3FA9FF;

    public static volatile boolean active;
    public static volatile UUID viewer = new UUID(0, 0);
    public static volatile Vec3 viewerPos = Vec3.ZERO;

    private SixEyesView() {
    }

    public static boolean sees(Entity e) {
        return active && e instanceof LivingEntity && e.level().isClientSide() && !e.getUUID().equals(viewer)
            && e.position().distanceToSqr(viewerPos) < RANGE * RANGE;
    }
}
