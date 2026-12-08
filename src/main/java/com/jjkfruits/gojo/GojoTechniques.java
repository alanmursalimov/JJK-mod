package com.jjkfruits.gojo;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.gojo.tech.BlueTask;
import com.jjkfruits.gojo.tech.PurpleTask;
import com.jjkfruits.gojo.tech.RedTask;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Satoru Gojo's techniques (Limitless + Six Eyes). Registration order = cycle order. */
public final class GojoTechniques {
    /**
     * Lapse: Blue. A toggle: press once to send Blue out, it follows your crosshair and drains energy while it is
     * out; press again to let it collapse (it drops everything it collected). Sneak when starting it for Maximum
     * Output (bigger, drains more).
     */
    public static final Technique BLUE = Techniques.register(new Technique("lapse_blue", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 240.0F : 120.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20;
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return data.blueActive;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (data.blueActive) {
                data.blueActive = false; // the task sees this next tick and collapses
                data.markDirty();
                return true;
            }
            Aim aim = Aim.of(player, 24);
            Vec3 at = aim.hitSomething ? aim.pulledBack(player, 1.5) : player.getEyePosition().add(player.getLookAngle().scale(10));
            data.blueActive = true;
            data.markDirty();
            GojoTasks.add(new BlueTask((ServerLevel) player.level(), player, at, player.isShiftKeyDown(), true));
            player.sendOverlayMessage(Component.literal(player.isShiftKeyDown() ? "Maximum Output: Blue" : "Cursed Technique Lapse: Blue").withColor(FX.GOJO_BLUE));
            return true;
        }
    });

    /** Reversal: Red. Sneak for Maximum Output (charges for a second; double blast radius, damage and knockback). */
    public static final Technique RED = Techniques.register(new Technique("reversal_red", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 440.0F : 220.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 200 : 100;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            boolean max = player.isShiftKeyDown();
            GojoTasks.add(new RedTask((ServerLevel) player.level(), player, max));
            player.sendOverlayMessage(Component.literal(max ? "Maximum Output: Red" : "Reversed Cursed Technique: Red").withColor(FX.RED));
            return true;
        }
    });

    /** After the 200% Purple is fired, cursed energy stays at 0 for this long (5 s), then recharges normally. */
    public static final int EXHAUST_TICKS = 100;

    /**
     * The 200% Purple's price: every other active technique stops (Infinity, Float, Blue, Domain Amplification, an
     * open domain), cursed energy drops to 0 and stays there until 5 s after the Purple is fired.
     */
    static void exhaust(ServerPlayer player, CursedData data, int ticks) {
        long now = player.level().getGameTime();
        data.infinity = false;
        if (data.floating) {
            GojoEvents.setFloating(player, data, false);
        }
        data.blueActive = false;
        if (data.sukuna) {
            com.jjkfruits.sukuna.technique.SukunaTechniques.dropAmplification(player);
        }
        com.jjkfruits.domain.Domain own = com.jjkfruits.domain.DomainManager.domainOf(player);
        if (own != null) {
            own.close();
        }
        data.energy = 0.0F;
        data.setCooldown(CursedPowers.EXHAUSTED, now, ticks);
        data.setCooldown(CursedPowers.BURNOUT, now, ticks);
        data.markDirty();
        CursedPowers.sync(player);
    }

    /**
     * Hollow Technique: Purple. Sneak for the chanted 200% version: needs a full cursed energy bar, kills anything it
     * touches, and leaves Gojo with no cursed energy for a while.
     */
    public static final Technique PURPLE = Techniques.register(new Technique("hollow_purple", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            // The 200% version takes ALL cursed energy; that is handled in activate (it needs a full bar).
            return p.isShiftKeyDown() ? 0.0F : 600.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return p.isShiftKeyDown() ? 20 * 45 : 20 * 25;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            boolean chanted = player.isShiftKeyDown();
            if (chanted && !player.isCreative() && data.energy < data.maxEnergy() - 0.5F) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.purple_needs_full").withStyle(ChatFormatting.DARK_PURPLE));
                return false;
            }
            PurpleTask task = new PurpleTask((ServerLevel) player.level(), player, chanted);
            if (chanted) {
                exhaust(player, data, task.chargeTicks() + EXHAUST_TICKS);
            }
            GojoTasks.add(task);
            return true;
        }
    });

    /** Infinity: toggle (also key B). While on, attacks from others stop before reaching you. */
    public static final Technique INFINITY = Techniques.register(new Technique("infinity", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 0.0F; // Infinity costs no cursed energy
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return data.infinity;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            data.infinity = !data.infinity;
            ServerLevel level = (ServerLevel) player.level();
            if (data.infinity) {
                FX.sphere(level, FX.dust(FX.LIGHT_BLUE, 0.8F), player.position().add(0, 1, 0), 1.6, 60, false);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.5F);
                player.sendOverlayMessage(Component.literal("Infinity: ON").withColor(FX.LIGHT_BLUE));
            } else {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
                player.sendOverlayMessage(Component.literal("Infinity: OFF").withStyle(ChatFormatting.GRAY));
            }
            return true;
        }
    });

    /** Teleport a short distance (Blue pulls you to the spot). */
    public static final Technique BLINK = Techniques.register(new Technique("blink", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 70.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 25;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Aim aim = Aim.of(player, 30);
            Vec3 target = aim.hitSomething ? aim.pulledBack(player, 1.2) : player.getEyePosition().add(player.getLookAngle().scale(30));
            target = target.subtract(0, player.getEyeHeight() * 0.5, 0);
            BlockPos feet = BlockPos.containing(target);
            ServerLevel level = (ServerLevel) player.level();
            // find room for the player around the target (step up to 2 blocks up)
            for (int up = 0; up <= 2; up++) {
                BlockPos p = feet.above(up);
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                    Vec3 dest = new Vec3(target.x, p.getY(), target.z);
                    if (!DomainManager.canTeleport(player, dest)) {
                        return false;
                    }
                    Vec3 from = player.position();
                    FX.line(level, FX.dust(FX.GOJO_BLUE, 1.0F), from.add(0, 1, 0), dest.add(0, 1, 0), 0.4);
                    FX.burst(level, ParticleTypes.REVERSE_PORTAL, from.add(0, 1, 0), 25, 0.3, 0.1);
                    player.teleportTo(dest.x, dest.y, dest.z);
                    player.fallDistance = 0;
                    FX.implode(level, FX.dust(FX.LIGHT_BLUE, 1.0F), dest.add(0, 1, 0), 2.0, 30);
                    level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.6F);
                    level.playSound(null, dest.x, dest.y, dest.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.8F);
                    return true;
                }
            }
            return false;
        }
    });

    /** Float: hover and fly freely using Limitless (drains energy while on). */
    public static final Technique FLOAT = Techniques.register(new Technique("float", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 0.0F; // Float is free, but lasts only 10 s
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData data) {
            return data.floating;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            GojoEvents.setFloating(player, data, !data.floating);
            return true;
        }
    });

    public static final Technique UNLIMITED_VOID = Techniques.register(new Technique("unlimited_void", Sorcerer.GOJO) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 800.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 90;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return UnlimitedVoid.cast(player);
        }
    });

    private GojoTechniques() {
    }

    static void init() {
    }
}
