package com.jjkfruits.client;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedInfusion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Cursed Energy Infusion aura: the infused weapon burns with dark blue / black cursed flames and sparks in the
 * owner's fruit colour, along the blade. Client side, for every nearby player whose infusion is on.
 */
final class InfusionAura {
    private static final int DARK_BLUE = 0x0B0B2E;
    private static final int BLACK = 0x05050C;

    private InfusionAura() {
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused()) {
            return;
        }
        for (Player p : level.players()) {
            if (p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > 64 * 64) {
                continue;
            }
            CursedData data = CursedData.get(p);
            if (!CursedInfusion.isOn(data)) {
                continue;
            }
            boolean firstPerson = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            int color = CursedInfusion.color(data);
            HumanoidArm main = p.getMainArm();
            if (CursedInfusion.isWeapon(p.getMainHandItem())) {
                blade(level, p, main, firstPerson, color, p.getMainHandItem());
            }
            if (CursedInfusion.isWeapon(p.getOffhandItem())) {
                blade(level, p, main.getOpposite(), firstPerson, color, p.getOffhandItem());
            }
        }
    }

    /** Particles along one blade, held in {@code arm}. */
    private static void blade(ClientLevel level, Player p, HumanoidArm arm, boolean firstPerson, int color, ItemStack stack) {
        RandomSource r = level.getRandom();
        float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        Vec3 base;
        Vec3 tip;
        if (firstPerson) {
            // the view model: hand in the lower corner, blade pointing up and forward
            Vec3 look = p.getViewVector(1.0F);
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : right.normalize();
            Vec3 up = right.cross(look).normalize();
            Vec3 eye = p.getEyePosition(1.0F);
            base = eye.add(look.scale(0.75)).add(right.scale(0.42 * side)).add(up.scale(-0.42));
            tip = eye.add(look.scale(1.05)).add(right.scale(0.28 * side)).add(up.scale(0.02));
        } else {
            // third person: the arm hangs at the side, the blade points forward and a bit up
            float yaw = p.yBodyRot * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            double handY = p.isCrouching() ? 0.55 : 0.72;
            base = p.position().add(right.scale(0.36 * side)).add(forward.scale(0.12)).add(0, handY, 0);
            tip = base.add(forward.scale(0.95)).add(0, 0.35, 0);
            if (p.swinging) {
                // mid-swing: sweep the blade through the attack arc
                float t = p.getAttackAnim(1.0F);
                tip = base.add(forward.scale(0.95)).add(0, 0.9 - 1.3 * t, 0);
            }
        }
        double length = stack.is(net.minecraft.world.item.Items.TRIDENT) || stack.is(net.minecraft.tags.ItemTags.SPEARS) ? 1.3 : 1.0;
        tip = base.add(tip.subtract(base).scale(length));
        int sparks = firstPerson ? 1 : 3;
        float scale = firstPerson ? 0.35F : 0.6F;
        for (int i = 0; i < sparks; i++) {
            Vec3 at = lerp(base, tip, 0.2 + r.nextDouble() * 0.8).add(jitter(r, 0.06));
            level.addParticle(new DustColorTransitionOptions(color, DARK_BLUE, scale), at.x, at.y, at.z, 0, 0.02, 0);
        }
        // black cursed flame licking up the blade
        Vec3 f = lerp(base, tip, 0.15 + r.nextDouble() * 0.85).add(jitter(r, 0.05));
        level.addParticle(new DustParticleOptions(r.nextBoolean() ? BLACK : DARK_BLUE, scale + 0.25F), f.x, f.y, f.z, 0, 0.03, 0);
        if (p.tickCount % (firstPerson ? 6 : 2) == 0) {
            Vec3 s = lerp(base, tip, 0.3 + r.nextDouble() * 0.7).add(jitter(r, 0.04));
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, s.x, s.y, s.z, 0, 0.012, 0);
        }
        if (!firstPerson && p.tickCount % 5 == 0) {
            Vec3 s = lerp(base, tip, r.nextDouble());
            level.addParticle(ParticleTypes.SMOKE, s.x, s.y, s.z, 0, 0.02, 0);
        }
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double t) {
        return a.add(b.subtract(a).scale(t));
    }

    private static Vec3 jitter(RandomSource r, double s) {
        return new Vec3((r.nextDouble() - 0.5) * 2 * s, (r.nextDouble() - 0.5) * 2 * s, (r.nextDouble() - 0.5) * 2 * s);
    }
}
