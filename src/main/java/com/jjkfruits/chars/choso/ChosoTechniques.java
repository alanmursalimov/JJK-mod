package com.jjkfruits.chars.choso;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Choso's Blood Manipulation. None of them costs cursed energy: every technique is paid in blood (health), see
 * {@link ChosoBlood}. Registration order = cycle order.
 */
public final class ChosoTechniques {
    /** Player var: 1 while Flowing Red Scale is on. */
    public static final String SCALE_VAR = "choso.scale";
    /** Player var: game time until which the next melee hit gets Blood Edge (0 = not charged). */
    public static final String EDGE_VAR = "choso.edge_until";

    static final double BEAM_RANGE = 50.0;
    static final int BEAM_PIERCE = 5;

    /**
     * Piercing Blood: an instant compressed blood beam, 50 blocks, pierces up to five living things and stops at solid
     * blocks. 22 damage each for 3 hearts. Sneak for Convergence: charge one second longer, 35 damage each for 4 hearts.
     */
    public static final Technique PIERCING_BLOOD = Techniques.register(new Technique("piercing_blood", Sorcerer.CHOSO) {
        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 20 * 4 : 20 * 2;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            boolean convergence = player.isShiftKeyDown();
            float price = convergence ? 8.0F : 6.0F;
            if (!ChosoBlood.canSpend(player, price)) {
                ChosoBlood.refuse(player);
                return false;
            }
            ChosoBlood.spend(player, price);
            ServerLevel level = (ServerLevel) player.level();
            if (convergence) {
                ChosoTasks.add(new ChosoTasks.Charge(level, player));
                player.sendOverlayMessage(Component.literal("Convergence").withColor(ChosoTasks.BRIGHT_RED));
            } else {
                fireBeam(level, player, false);
            }
            return true;
        }
    });

    /** Supernova: eight blood orbs circle Choso and burst outward. 2 hearts. */
    public static final Technique SUPERNOVA = Techniques.register(new Technique("supernova", Sorcerer.CHOSO) {
        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 6;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!ChosoBlood.canSpend(player, 4.0F)) {
                ChosoBlood.refuse(player);
                return false;
            }
            ChosoBlood.spend(player, 4.0F);
            ChosoTasks.add(new ChosoTasks.Supernova((ServerLevel) player.level(), player));
            return true;
        }
    });

    /** Slicing Exorcism: a spinning blood disk flies 20 blocks forward and back, cutting everything it passes. 1.5 hearts. */
    public static final Technique SLICING_EXORCISM = Techniques.register(new Technique("slicing_exorcism", Sorcerer.CHOSO) {
        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 3;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!ChosoBlood.canSpend(player, 3.0F)) {
                ChosoBlood.refuse(player);
                return false;
            }
            ChosoBlood.spend(player, 3.0F);
            com.jjkfruits.network.GesturePayload.send(player, com.jjkfruits.network.GesturePayload.Gesture.DISK_THROW, 7);
            FX.sound((ServerLevel) player.level(), player.getEyePosition(), ModSounds.WHOOSH, 1.0F, 1.3F);
            ChosoTasks.add(new ChosoTasks.Disk((ServerLevel) player.level(), player));
            return true;
        }
    });

    /** Flowing Red Scale: a toggle. Strength II, Speed II and Haste II while on; drains 1 health every 3 seconds. */
    public static final Technique FLOWING_RED_SCALE = Techniques.register(new Technique("flowing_red_scale", Sorcerer.CHOSO) {
        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return data.getVar(SCALE_VAR, 0.0) > 0.5;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (isToggledOn(data)) {
                data.setVar(SCALE_VAR, 0.0);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.choso.scale_off").withStyle(ChatFormatting.DARK_RED));
                return true;
            }
            if (!ChosoBlood.canSpend(player, 0.0F)) {
                ChosoBlood.refuse(player);
                return false;
            }
            data.setVar(SCALE_VAR, 1.0);
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.choso.scale_on").withColor(ChosoTasks.BRIGHT_RED));
            return true;
        }
    });

    /** Blood Edge: hardens the blood on the hand. The next melee hit within 5 seconds deals +10 and Wither I for 3 s. 1 heart. */
    public static final Technique BLOOD_EDGE = Techniques.register(new Technique("blood_edge", Sorcerer.CHOSO) {
        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 8;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (!ChosoBlood.canSpend(player, 2.0F)) {
                ChosoBlood.refuse(player);
                return false;
            }
            ChosoBlood.spend(player, 2.0F);
            data.setVar(EDGE_VAR, (double) (player.level().getGameTime() + 100));
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.choso.edge_on").withColor(ChosoTasks.BRIGHT_RED));
            return true;
        }
    });

    private ChosoTechniques() {
    }

    public static void init() {
    }

    /** One living thing the beam went through, with its distance from the caster. */
    private record Hit(LivingEntity entity, double distance) {
    }

    /**
     * The beam itself: from the eyes along the look direction, up to {@link #BEAM_RANGE} blocks or the first solid block.
     * Shared with the convergence charge (which fires it later with the look direction at that moment).
     */
    static void fireBeam(ServerLevel level, ServerPlayer player, boolean convergence) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(BEAM_RANGE));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();

        List<Hit> hits = new ArrayList<>();
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, stop).inflate(1.5),
                t2 -> t2 != player && t2.isAlive() && !t2.isSpectator())) {
            Optional<Vec3> entry = t.getBoundingBox().inflate(0.3).clip(eye, stop);
            entry.ifPresent(p -> hits.add(new Hit(t, eye.distanceTo(p))));
        }
        hits.sort((a, b) -> Double.compare(a.distance(), b.distance()));

        float damage = convergence ? 35.0F : 22.0F;
        int color = convergence ? ChosoTasks.BRIGHT_RED : ChosoTasks.RED_DUST;
        int count = Math.min(BEAM_PIERCE, hits.size());
        for (int i = 0; i < count; i++) {
            LivingEntity target = hits.get(i).entity();
            target.hurtServer(level, CursedPowers.damage(level, CursedPowers.CURSED_TECHNIQUE, player), damage);
            FX.burst(level, FX.dust(color, 1.2F), target.position().add(0, target.getBbHeight() * 0.6, 0), 14, 0.35, 0.15);
        }
        // the stronger shot is twice as thick
        Vec3 from = eye.add(player.getLookAngle().scale(0.9)).add(0, -0.3, 0);
        Vfx.beam(level, from, stop, convergence ? 0.28F : 0.14F, Sorcerer.CHOSO.color, convergence ? 12 : 9);
        FX.line(level, FX.dust(color, 0.8F), from, stop, 1.5);
        // The end of the beam: blood splashes on the block it hit, or fades into a mist at maximum range.
        Vfx.burst(level, stop, convergence ? 2.0F : 1.2F, Sorcerer.CHOSO.color, 8);
        FX.explode(level, FX.dust(color, 1.3F), stop, convergence ? 14 : 8, 0.45);
        FX.burst(level, ParticleTypes.CRIMSON_SPORE, stop, 10, 0.4, 0.05);
        if (block.getType() != HitResult.Type.MISS) {
            FX.sound(level, stop, ModSounds.IMPACT, convergence ? 1.4F : 0.8F, 1.2F);
        }
        FX.sound(level, eye, ModSounds.BLOOD, convergence ? 1.8F : 1.2F, convergence ? 0.8F : 1.2F);
    }
}
