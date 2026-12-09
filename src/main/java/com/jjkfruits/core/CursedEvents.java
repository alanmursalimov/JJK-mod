package com.jjkfruits.core;

import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Game-bus events shared by both characters. */
public final class CursedEvents {
    /** Energy regenerated per tick (full bar in 25 seconds). */
    public static final float REGEN_PER_TICK = 3.0F;
    public static final float BLACK_FLASH_CHANCE = 0.07F;

    private CursedEvents() {
    }

    public static void registerGameEvents(IEventBus bus) {
        bus.addListener(EntityLeaveLevelEvent.class, CursedEvents::onEntityLeave);
        bus.addListener(EntityTickEvent.Pre.class, CursedEvents::onEntityTick);
        bus.addListener(CursedEvents::onPlayerTick);
        bus.addListener(CursedEvents::onLogin);
        bus.addListener(CursedEvents::onRespawn);
        bus.addListener(CursedEvents::onChangeDimension);
        bus.addListener(CursedEvents::onBlackFlash);
        CursedInfusion.register(bus);
    }

    /**
     * How the fruits come into the world: a chest thrown into water becomes Gojo's fruit, a chest thrown into lava
     * becomes Sukuna's. Only while that fruit does not exist yet and nobody holds its power; otherwise nothing
     * happens (and the chest burns in lava as usual).
     */
    private static void onEntityTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item) || !(item.level() instanceof ServerLevel level)
            || !item.getItem().is(net.minecraft.world.item.Items.CHEST)) {
            return;
        }
        net.minecraft.core.BlockPos pos = item.blockPosition();
        net.minecraft.world.level.material.FluidState fluid = level.getFluidState(pos);
        if (fluid.isEmpty()) {
            fluid = level.getFluidState(net.minecraft.core.BlockPos.containing(item.getX(), item.getY() - 0.2, item.getZ()));
        }
        Sorcerer kind = fluid.is(net.minecraft.tags.FluidTags.WATER) ? Sorcerer.GOJO
            : fluid.is(net.minecraft.tags.FluidTags.LAVA) ? Sorcerer.SUKUNA : null;
        net.minecraft.world.entity.item.ItemEntity catalyst = null;
        if (kind == Sorcerer.GOJO) {
            // A catalyst item next to the chest in the water picks one of the newer fruits instead (FruitBirth).
            for (net.minecraft.world.entity.item.ItemEntity other : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    item.getBoundingBox().inflate(2.0), e -> e != item && e.isAlive() && FruitBirth.catalystFor(e.getItem()) != null)) {
                catalyst = other;
                kind = FruitBirth.catalystFor(other.getItem());
                break;
            }
        }
        if (kind == null || CursedFruitItem.of(kind) == null) {
            return;
        }
        net.minecraft.world.item.ItemStack fruit = CursedFruitItem.mint(level.getServer(), CursedFruitItem.of(kind));
        if (fruit == null) {
            return;
        }
        if (catalyst != null) {
            catalyst.getItem().shrink(1);
            if (catalyst.getItem().isEmpty()) {
                catalyst.discard();
            }
        }
        item.getItem().shrink(1);
        if (item.getItem().isEmpty()) {
            item.discard();
        }
        net.minecraft.world.phys.Vec3 c = item.position().add(0, 0.3, 0);
        net.minecraft.world.entity.item.ItemEntity born = new net.minecraft.world.entity.item.ItemEntity(level, c.x, c.y + 0.2, c.z, fruit);
        born.setDeltaMovement(0, 0.35, 0);
        born.setPickUpDelay(20);
        level.addFreshEntity(born);
        int color = kind.color;
        FX.explode(level, FX.dust(color, 1.6F), c, 60, 0.4);
        FX.burst(level, kind != Sorcerer.SUKUNA ? net.minecraft.core.particles.ParticleTypes.BUBBLE_POP : net.minecraft.core.particles.ParticleTypes.LAVA, c, 20, 0.4, 0.1);
        FX.burst(level, net.minecraft.core.particles.ParticleTypes.END_ROD, c, 15, 0.3, 0.08);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, kind != Sorcerer.SUKUNA ? 1.6F : 0.6F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, kind != Sorcerer.SUKUNA ? 1.8F : 0.7F);
    }

    /** The one valid fruit was destroyed (lava, cactus, despawn, the void): a new one may exist. */
    private static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item
            && item.getItem().getItem() instanceof CursedFruitItem fruit) {
            net.minecraft.world.entity.Entity.RemovalReason reason = item.getRemovalReason();
            if (reason == net.minecraft.world.entity.Entity.RemovalReason.KILLED || reason == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED) {
                FruitRegistry.get(level.getServer()).lose(fruit.sorcerer(), CursedFruitItem.serialOf(item.getItem()));
            }
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.hasAny()) {
            if (data.consumeDirty()) {
                CursedPowers.sync(player);
            }
            return;
        }
        if (player.isAlive() && !data.onCooldown(CursedPowers.EXHAUSTED, player.level().getGameTime())) {
            data.addEnergy(REGEN_PER_TICK);
        }
        // Sync at most every 4 ticks (energy changes every tick).
        if (player.tickCount % 4 == 0 && data.consumeDirty()) {
            CursedPowers.sync(player);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CursedPowers.refresh(player);
            CursedPowers.sync(player);
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CursedData data = CursedData.get(player);
            data.energy = data.maxEnergy();
            data.infinity = false;
            data.floating = false;
            data.blueActive = false;
            CursedPowers.refresh(player);
            CursedPowers.sync(player);
        }
    }

    private static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CursedPowers.refresh(player);
            CursedPowers.sync(player);
        }
    }

    /** Black Flash: any sorcerer's melee hit has a small chance to land a Black Flash (x2.5 damage, energy back). */
    private static void onBlackFlash(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || event.getSource().getDirectEntity() != attacker) {
            return;
        }
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK) || !CursedPowers.isSorcerer(attacker)) {
            return;
        }
        if (attacker.getRandom().nextFloat() >= BLACK_FLASH_CHANCE) {
            return;
        }
        LivingEntity target = event.getEntity();
        event.setAmount(event.getAmount() * 2.5F);
        CursedData.get(attacker).addEnergy(150.0F);
        ServerLevel level = (ServerLevel) attacker.level();
        FX.blackFlash(level, target.position().add(0, target.getBbHeight() * 0.6, 0));
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.6F);
        attacker.sendOverlayMessage(Component.translatable("message.jjkfruits.black_flash").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }
}
