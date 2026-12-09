package com.jjkfruits.chars.yuta;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Authentic Mutual Love. A closed barrier domain whose floor is covered with swords. Every two
 * seconds one random sword fires its stored technique at a random victim: 12 domain damage, with a beam in the
 * colour of the technique Yuta copied (Yuta's own colour when nothing is copied).
 */
public final class YutaDomain extends Domain {
    public static final int RADIUS = 13;
    public static final int DURATION = 20 * 30;
    private static final int SWORD_COUNT = 36;
    private static final int FIRE_PERIOD = 40;
    private static final float FIRE_DAMAGE = 12.0F;

    private final int swordColor;
    private final List<ArmorStand> swords = new ArrayList<>();

    private YutaDomain(ServerLevel level, ServerPlayer caster, int swordColor) {
        super(level, caster, Sorcerer.YUTA, RADIUS, DURATION);
        this.swordColor = swordColor;
    }

    static boolean cast(ServerPlayer player, @Nullable Technique copied) {
        int color = copied != null ? copied.owner.color : Sorcerer.YUTA.color;
        YutaDomain domain = new YutaDomain((ServerLevel) player.level(), player, color);
        DomainManager.Result r = DomainManager.open(domain);
        switch (r) {
            case OPENED, CLASH -> {
                return true;
            }
            case TOO_CLOSE -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_too_close").withStyle(ChatFormatting.GRAY));
            case ALREADY_OPEN -> player.sendOverlayMessage(Component.translatable("message.jjkfruits.domain_already").withStyle(ChatFormatting.GRAY));
        }
        return false;
    }

    @Override
    public Component displayName() {
        return Component.translatable("domain.jjkfruits.authentic_mutual_love");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return YutaContent.DOMAIN_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return YutaContent.DOMAIN_FLOOR.get().defaultBlockState();
    }

    @Override
    protected void decorate() {
        if (!this.swords.isEmpty()) {
            return;
        }
        for (int i = 0; i < SWORD_COUNT; i++) {
            Vec3 p = randomFloorPos(this.radius - 3.0);
            ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, this.level);
            stand.setPos(p.x, p.y, p.z);
            stand.setYRot(this.level.getRandom().nextFloat() * 360.0F);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.setNoBasePlate(true);
            stand.setShowArms(true);
            stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(this.level.getRandom().nextBoolean() ? Items.IRON_SWORD : Items.DIAMOND_SWORD));
            // Arm angled down so the blade points into the ground.
            stand.setRightArmPose(new Rotations(-75.0F + this.level.getRandom().nextFloat() * 10.0F, 0.0F, this.level.getRandom().nextFloat() * 30.0F - 15.0F));
            this.level.addFreshEntity(stand);
            this.swords.add(stand);
        }
    }

    @Override
    protected void tickEffects() {
        if (this.age() % 3 == 0) {
            Vec3 p = randomFloorPos(this.radius - 1.0).add(0, 1.2 + this.level.getRandom().nextDouble() * 2.5, 0);
            FX.point(this.level, FX.dust(0xFFC0E0, 1.0F), p);
        }
        if (this.age() % 10 == 0 && !this.swords.isEmpty()) {
            ArmorStand s = this.swords.get(this.level.getRandom().nextInt(this.swords.size()));
            FX.point(this.level, FX.dust(this.swordColor, 1.2F), s.position().add(0, 1.6, 0));
        }
        if (this.age() > 0 && this.age() % FIRE_PERIOD == 0 && !this.swords.isEmpty()) {
            List<LivingEntity> victims = new ArrayList<>();
            forEachVictim(victims::add);
            if (!victims.isEmpty()) {
                fire(victims.get(this.level.getRandom().nextInt(victims.size())));
            }
        }
    }

    /** One sword fires at the victim: a beam in the sword colour and domain damage. */
    private void fire(LivingEntity victim) {
        ArmorStand sword = this.swords.get(this.level.getRandom().nextInt(this.swords.size()));
        Vec3 from = sword.position().add(0, 1.4, 0);
        Vec3 to = victim.position().add(0, victim.getBbHeight() / 2, 0);
        FX.line(this.level, FX.dust(this.swordColor, 1.6F), from, to, 0.35);
        FX.burst(this.level, ParticleTypes.CRIT, to, 12, 0.4, 0.2);
        this.level.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_HIT, SoundSource.AMBIENT, 1.0F, 1.3F);
        LivingEntity caster = caster();
        victim.hurtServer(this.level, caster != null ? CursedPowers.damage(this.level, CursedPowers.DOMAIN, caster) : CursedPowers.damage(this.level, CursedPowers.DOMAIN, victim), FIRE_DAMAGE);
        if (victim instanceof ServerPlayer p) {
            FX.flash(p, this.swordColor, 0.45F, 12);
        }
    }

    @Override
    protected void onClosed() {
        for (ArmorStand s : this.swords) {
            s.discard();
        }
        this.swords.clear();
        FX.flashAround(this.level, this.centerVec, this.radius + 10, 0xFFFFFF, 0.6F, 10);
    }
}
