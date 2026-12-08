package com.jjkfruits.gojo;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.registry.ModBlocks;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Unlimited Void. Everyone trapped inside receives infinite information: they are frozen in
 * place, cannot act, and their mind slowly gives out (damage over time, lethal before the domain ends).
 * The only way out: use an Ender Pearl. It does not fly; it rips you out of the information flood and drops you
 * at a random spot inside the domain, left at low health but free to move.
 */
public final class UnlimitedVoid extends Domain {
    public static final int RADIUS = 16;
    public static final int DURATION = 20 * 15;
    /** Ticks before the information overload starts hurting (time to reach for a pearl). */
    private static final int GRACE = 50;
    private static final Identifier FREEZE_SPEED = JJKFruits.id("unlimited_void_freeze");
    private static final Identifier FREEZE_JUMP = JJKFruits.id("unlimited_void_freeze_jump");
    private static final float ESCAPE_HEALTH = 4.0F;

    private final Set<UUID> escaped = new HashSet<>();
    private final Map<UUID, Vec3> lockedAt = new HashMap<>();

    private UnlimitedVoid(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.GOJO, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        UnlimitedVoid domain = new UnlimitedVoid((ServerLevel) player.level(), player);
        DomainManager.Result r = DomainManager.open(domain);
        switch (r) {
            case OPENED -> {
                return true;
            }
            case CLASH -> {
                return true; // energy is spent in a clash too
            }
            case TOO_CLOSE -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_too_close").withStyle(ChatFormatting.GRAY));
            case ALREADY_OPEN -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_already").withStyle(ChatFormatting.GRAY));
        }
        return false;
    }

    @Override
    public Component displayName() {
        return Component.translatable("domain.jjkfruits.unlimited_void");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return ModBlocks.VOID_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return ModBlocks.VOID_FLOOR.get().defaultBlockState();
    }

    @Override
    public boolean isParalyzed(LivingEntity entity) {
        return !this.escaped.contains(entity.getUUID());
    }

    @Override
    protected void onOpened() {
        LivingEntity caster = caster();
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 2.0F, 1.4F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 3.0F, 0.5F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, 0xFFFFFF, 0.9F, 20);
        FX.shakeAround(this.level, this.centerVec, this.radius + 20, 0.6F, 15);
        if (caster != null) {
            FX.explode(this.level, FX.dust(FX.LIGHT_BLUE, 2.0F), caster.position().add(0, 1, 0), 80, 0.8);
        }
        forEachVictim(e -> {
            freeze(e);
            if (e instanceof ServerPlayer p) {
                p.sendSystemMessage(Component.translatable("message.jjkfruits.void_trapped").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
            }
        });
    }

    private void freeze(LivingEntity e) {
        this.lockedAt.put(e.getUUID(), e.position());
        addModifier(e.getAttribute(Attributes.MOVEMENT_SPEED), FREEZE_SPEED);
        addModifier(e.getAttribute(Attributes.JUMP_STRENGTH), FREEZE_JUMP);
    }

    private static void addModifier(AttributeInstance inst, Identifier id) {
        if (inst != null) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private void unfreeze(LivingEntity e) {
        this.lockedAt.remove(e.getUUID());
        AttributeInstance s = e.getAttribute(Attributes.MOVEMENT_SPEED);
        if (s != null) {
            s.removeModifier(FREEZE_SPEED);
        }
        AttributeInstance j = e.getAttribute(Attributes.JUMP_STRENGTH);
        if (j != null) {
            j.removeModifier(FREEZE_JUMP);
        }
    }

    @Override
    protected void tickEffects() {
        // The void: stars, galaxies, light streaming everywhere.
        Vec3 c = this.centerVec.add(0, 4, 0);
        for (int i = 0; i < 6; i++) {
            Vec3 p = this.centerVec.add(rand() * this.radius * 0.8, Math.abs(rand()) * this.radius * 0.7, rand() * this.radius * 0.8);
            FX.point(this.level, i % 2 == 0 ? ParticleTypes.END_ROD : FX.dust(0xDDEEFF, 0.6F), p);
        }
        // a slowly turning galaxy overhead
        double spin = this.age * 0.04;
        for (int arm = 0; arm < 3; arm++) {
            for (int k = 0; k < 4; k++) {
                double rr = 1.5 + k * 2.2 + (this.age % 7) * 0.1;
                double a = spin + arm * (Math.PI * 2 / 3) + rr * 0.35;
                FX.point(this.level, FX.dust(k % 2 == 0 ? 0x9ED8FF : 0xE0C8FF, 1.2F), c.add(Math.cos(a) * rr, 6 + Math.sin(this.age * 0.05) * 0.5, Math.sin(a) * rr));
            }
        }
        if (this.age % 40 == 0) {
            this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 2.0F, 0.5F);
        }

        forEachVictim(e -> {
            if (this.escaped.contains(e.getUUID())) {
                return;
            }
            if (!this.lockedAt.containsKey(e.getUUID())) {
                freeze(e);
            }
            // hold them still
            Vec3 lock = this.lockedAt.get(e.getUUID());
            if (lock != null && e.position().distanceToSqr(lock) > 0.04) {
                e.teleportTo(lock.x, lock.y, lock.z);
            }
            e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
            e.hurtMarked = true;
            if (e.tickCount % 20 == 0) {
                e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false, false));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 4, false, false, false));
                e.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 40, 4, false, false, false));
            }
            // information pouring into their head
            Vec3 head = e.getEyePosition();
            FX.implode(this.level, FX.dust(this.age % 4 < 2 ? 0xFFFFFF : 0x9ED8FF, 0.5F), head, 2.5, 3);
            if (this.age > GRACE && (this.age - GRACE) % 20 == 0) {
                float dmg = Math.max(2.0F, e.getMaxHealth() * 0.08F);
                LivingEntity caster = caster();
                e.hurtServer(this.level, caster != null ? CursedPowers.damage(this.level, CursedPowers.DOMAIN, caster) : CursedPowers.damage(this.level, CursedPowers.DOMAIN, e), dmg);
                if (e instanceof ServerPlayer p) {
                    FX.flash(p, 0xFFFFFF, 0.5F, 10);
                    FX.shake(p, 0.4F, 10);
                }
            } else if (e instanceof ServerPlayer p && this.age % 30 == 5) {
                FX.flash(p, 0xBFE6FF, 0.25F, 14);
            }
            if (e instanceof ServerPlayer p && this.age == GRACE - 30) {
                p.sendOverlayMessage(Component.translatable("message.jjkfruits.void_hint").withStyle(ChatFormatting.DARK_AQUA));
            }
        });
    }

    private double rand() {
        return this.level.getRandom().nextDouble() * 2 - 1;
    }

    /** Ender Pearl escape. */
    @Override
    public boolean onTrappedUseItem(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        if (isCaster(player) || this.escaped.contains(player.getUUID()) || !stack.is(Items.ENDER_PEARL)) {
            return false;
        }
        if (player.getCooldowns().isOnCooldown(stack)) {
            return true;
        }
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        player.getCooldowns().addCooldown(stack, 20);
        Vec3 from = player.position();
        Vec3 to = randomFloorPos(this.radius - 3);
        this.escaped.add(player.getUUID());
        unfreeze(player);
        player.removeEffect(MobEffects.NAUSEA);
        player.removeEffect(MobEffects.WEAKNESS);
        player.removeEffect(MobEffects.MINING_FATIGUE);
        player.teleportTo(to.x, to.y, to.z);
        player.fallDistance = 0;
        if (player.getHealth() > ESCAPE_HEALTH) {
            player.setHealth(ESCAPE_HEALTH);
        }
        FX.burst(this.level, ParticleTypes.PORTAL, from.add(0, 1, 0), 60, 0.5, 0.5);
        FX.burst(this.level, ParticleTypes.REVERSE_PORTAL, to.add(0, 1, 0), 60, 0.5, 0.2);
        this.level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.6F);
        this.level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.8F);
        FX.flash(player, 0x6A0DAD, 0.6F, 20);
        player.sendSystemMessage(Component.translatable("message.jjkfruits.void_escaped").withStyle(ChatFormatting.LIGHT_PURPLE));
        LivingEntity caster = caster();
        if (caster instanceof ServerPlayer gojo) {
            gojo.sendOverlayMessage(Component.translatable("message.jjkfruits.void_someone_escaped", player.getDisplayName()).withStyle(ChatFormatting.AQUA));
        }
        return true;
    }

    @Override
    protected void onClosed() {
        for (UUID id : this.trapped) {
            if (this.level.getEntity(id) instanceof LivingEntity e) {
                unfreeze(e);
                e.removeEffect(MobEffects.NAUSEA);
            }
        }
        this.lockedAt.clear();
        if (caster() instanceof ServerPlayer gojo) {
            CursedData d = CursedData.get(gojo);
            d.setCooldown(CursedPowers.BURNOUT, this.level.getGameTime(), 100);
        }
        FX.explode(this.level, FX.dust(FX.WHITE, 2.0F), this.centerVec.add(0, 2, 0), 100, 1.0);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 3.0F, 0.6F);
    }
}
