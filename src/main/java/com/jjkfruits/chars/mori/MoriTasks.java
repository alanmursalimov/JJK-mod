package com.jjkfruits.chars.mori;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.curse.Bond;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.quest.QuestTrackers;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;
import com.jjkfruits.util.Vfx;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ink that needs more than one tick. Server side; the client draws the same lengths of time from {@link InkFxPayload}. */
public final class MoriTasks {
    public static final int SEAL_TICKS = 24;
    /** Ground the binding stroke covers per tick, and its reach. */
    public static final double STROKE_SPEED = 1.25;
    public static final double STROKE_LENGTH = 10.0;
    public static final int ROOT_TICKS = 40;
    public static final int GATHER_TICKS = 40;
    /** The tide: lanes beside each other, each following its own ground. */
    public static final int TIDE_LANES = 9;
    public static final double LANE_WIDTH = 1.25;
    public static final double TIDE_LENGTH = 30.0;

    private static final ResourceKey<DamageType> INK = ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("mori_ink"));
    private static final Identifier ROOT = JJKFruits.id("mori_root");
    private static final double SEAL_LEASH = 20.0;
    private static final float STROKE_DAMAGE = 6.0F;
    private static final double TIDE_HEIGHT = 4.0;

    /** One piece of work: false when it is finished. */
    interface Task {
        boolean tick();
    }

    private static final List<Task> TASKS = new ArrayList<>();
    /** Dark enough for Vfx to draw it as ink. */
    private static final int INK_BLACK = 0x101014;

    private MoriTasks() {
    }

    static void add(Task task) {
        TASKS.add(task);
    }

    static void tick() {
        for (Task t : List.copyOf(TASKS)) {
            if (!t.tick()) {
                TASKS.remove(t);
            }
        }
    }

    static void clear() {
        TASKS.clear();
    }

    static boolean isBeingSealed(CurseBase curse) {
        return TASKS.stream().anyMatch(t -> t instanceof Seal s && s.curse == curse);
    }

    /** Whether the player already writes or gathers: one brush, one work. */
    static boolean isBusy(ServerPlayer player) {
        return TASKS.stream().anyMatch(t -> t instanceof Seal s && s.player == player || t instanceof Tide w && w.player == player && w.age < GATHER_TICKS);
    }

    static final class Seal implements Task {
        private final ServerPlayer player;
        private final CurseBase curse;
        private int age;

        Seal(ServerPlayer player, CurseBase curse) {
            this.player = player;
            this.curse = curse;
        }

        @Override
        public boolean tick() {
            ServerLevel level = this.player.level();
            if (!this.curse.isAlive() || !this.player.isAlive() || this.player.isRemoved() || this.curse.level() != level
                || this.curse.distanceToSqr(this.player) > SEAL_LEASH * SEAL_LEASH) {
                InkFxPayload.send(level, InkFxPayload.Kind.BREAK, this.curse, this.player, this.curse.position(), Vec3.ZERO, List.of());
                return false;
            }
            // Mob.updateControlFlags gives these back by itself, so a broken seal needs no clean-up
            for (Goal.Flag flag : new Goal.Flag[] {Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP}) {
                this.curse.goalSelector.disableControlFlag(flag);
            }
            this.curse.getNavigation().stop();
            this.curse.setDeltaMovement(Vec3.ZERO);
            if (this.age % 6 == 0) {
                level.playSound(null, this.curse.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 1.2F, 0.7F + this.age * 0.02F);
            }
            if (++this.age < SEAL_TICKS) {
                return true;
            }
            Scrolls scrolls = Scrolls.get(this.player);
            scrolls.add(this.player, this.curse);
            QuestTrackers.exorcised(this.player, this.curse);
            ExperienceOrb.award(level, this.curse.position(), this.curse.getExperienceReward(level, this.player));
            this.player.sendOverlayMessage(Component.translatable("message.jjkfruits.mori.sealed", this.curse.getType().getDescription(),
                scrolls.list.size(), Scrolls.MAX).withStyle(ChatFormatting.GRAY));
            FX.sound(level, this.curse.position(), ModSounds.IMPACT, 1.4F, 0.8F); // the stamp
            Vfx.wave(level, this.curse.position(), this.curse.getBbWidth() + 2.0F, INK_BLACK, 12);
            Vfx.burst(level, this.curse.getBoundingBox().getCenter(), this.curse.getBbHeight() * 0.9F, INK_BLACK, 10);
            level.playSound(null, this.curse.blockPosition(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 1.5F, 0.6F);
            this.curse.discard();
            return false;
        }
    }

    static final class Stroke implements Task {
        private final ServerPlayer player;
        private final List<Vec3> path;
        private final Set<LivingEntity> touched = new HashSet<>();
        private int age;

        Stroke(ServerPlayer player, List<Vec3> path) {
            this.player = player;
            this.path = path;
        }

        @Override
        public boolean tick() {
            ServerLevel level = this.player.level();
            int from = (int) (this.age * STROKE_SPEED / InkPath.STEP);
            int to = (int) (++this.age * STROKE_SPEED / InkPath.STEP);
            for (int i = from; i < Math.min(to, this.path.size()); i++) {
                for (LivingEntity e : reached(this.player, this.path.get(i), 1.8, 1.6)) {
                    if (this.touched.add(e) && e.hurtServer(level, CursedPowers.damage(level, INK, this.player), STROKE_DAMAGE) && e.isAlive()) {
                        add(new Root(e));
                        InkFxPayload.send(level, InkFxPayload.Kind.ROOT, e, this.player, e.position(), Vec3.ZERO, List.of());
                        level.playSound(null, e.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.2F, 0.6F);
                    }
                }
            }
            return to < this.path.size();
        }
    }

    /** Holds the legs. The modifiers are never saved, so nothing can stay rooted. */
    private static final class Root implements Task {
        private final LivingEntity victim;
        private int left = ROOT_TICKS;

        Root(LivingEntity victim) {
            this.victim = victim;
        }

        @Override
        public boolean tick() {
            boolean hold = this.left-- > 0 && this.victim.isAlive();
            for (var attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
                AttributeInstance a = this.victim.getAttribute(attribute);
                if (a != null && hold) {
                    a.addOrUpdateTransientModifier(new AttributeModifier(ROOT, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                } else if (a != null && TASKS.stream().noneMatch(t -> t != this && t instanceof Root r && r.victim == this.victim)) {
                    a.removeModifier(ROOT);
                }
            }
            if (hold && !(this.victim instanceof ServerPlayer)) {
                Vec3 v = this.victim.getDeltaMovement();
                this.victim.setDeltaMovement(0, Math.min(v.y, 0), 0);
            }
            return hold;
        }
    }

    static final class Tide implements Task {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final List<Identifier> curses;
        private final float damage;
        private final Set<LivingEntity> touched = new HashSet<>();
        private final List<List<Vec3>> lanes = new ArrayList<>();
        private Vec3 dir = Vec3.ZERO;
        private int age;

        Tide(ServerPlayer player, List<Scroll> scrolls, float damage) {
            this.player = player;
            this.level = player.level();
            this.curses = scrolls.stream().map(s -> s.curse).toList();
            this.damage = damage;
            InkFxPayload.send(this.level, InkFxPayload.Kind.GATHER, player, player, player.position(), Vec3.ZERO, this.curses);
            FX.sound(this.level, player.position(), ModSounds.SHADOW, 1.4F, 0.6F);
        }

        @Override
        public boolean tick() {
            if (this.player.isRemoved() || this.player.level() != this.level || this.age < GATHER_TICKS && !this.player.isAlive()) {
                return false;
            }
            if (this.age < GATHER_TICKS) {
                gather();
            } else {
                roll((this.age - GATHER_TICKS) / InkPath.STEP);
            }
            return ++this.age - GATHER_TICKS <= TIDE_LENGTH;
        }

        private void gather() {
            this.player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 3, false, false, false));
            if (this.age % 8 == 0) {
                this.level.playSound(null, this.player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.2F, 1.2F - this.age * 0.015F);
                this.level.playSound(null, this.player.blockPosition(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.PLAYERS, 0.8F, 0.5F + this.age * 0.01F);
            }
            if (this.age < GATHER_TICKS - 1) {
                return;
            }
            // Only now does the wave get its direction: the long wind-up can be aimed
            this.dir = Vec3.directionFromRotation(0, this.player.getYRot());
            Vec3 from = this.player.position();
            this.lanes.addAll(lanes(this.level, from, this.dir));
            InkFxPayload.send(this.level, InkFxPayload.Kind.TIDE, null, this.player, from, this.dir, this.curses);
            FX.sound(this.level, from, ModSounds.IMPACT_HEAVY, 2.0F, 0.7F);
            Vfx.wave(this.level, from, 4.0F, INK_BLACK, 14);
            this.level.playSound(null, this.player.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 2.0F, 0.5F);
            FX.shakeAround(this.level, from, 24.0, 0.8F, 14);
        }

        private void roll(double step) {
            boolean moving = false;
            for (List<Vec3> lane : this.lanes) {
                for (int i = (int) step; i < Math.min(step + 1 / InkPath.STEP, lane.size()); i++) {
                    moving = true;
                    for (LivingEntity e : reached(this.player, lane.get(i), LANE_WIDTH + 0.4, TIDE_HEIGHT)) {
                        if (this.touched.add(e) && e.hurtServer(this.level, CursedPowers.damage(this.level, INK, this.player), this.damage)) {
                            e.knockback(1.6, -this.dir.x, -this.dir.z);
                            e.push(0, 0.25, 0);
                            e.hurtMarked = true;
                        }
                    }
                }
            }
            if (moving && this.age % 4 == 0) {
                Vec3 at = this.player.position().add(this.dir.scale(step * InkPath.STEP));
                this.level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1.8F, 0.5F);
            }
        }
    }

    /** The ground each part of the tide runs over; used by both sides. */
    public static List<List<Vec3>> lanes(Level level, Vec3 from, Vec3 dir) {
        List<List<Vec3>> out = new ArrayList<>();
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        for (int i = 0; i < TIDE_LANES; i++) {
            Vec3 start = from.add(side.scale((i - (TIDE_LANES - 1) / 2.0) * LANE_WIDTH)).add(dir);
            out.add(InkPath.trace(level, start, dir, TIDE_LENGTH));
        }
        return out;
    }

    /** Everyone the ink at this point touches and may hurt. */
    private static List<LivingEntity> reached(ServerPlayer player, Vec3 at, double width, double height) {
        return player.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, width, 0, width).expandTowards(0, height, 0).expandTowards(0, -0.6, 0),
            e -> e.isAlive() && !e.isSpectator() && Bond.mayHarm(player, e));
    }
}
