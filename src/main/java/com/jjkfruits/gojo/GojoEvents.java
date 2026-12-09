package com.jjkfruits.gojo;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedEvents;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Game-bus logic for Gojo: Infinity, Six Eyes, Float. */
public final class GojoEvents {
    private static final double INFINITY_RADIUS = 3.5;

    private GojoEvents() {
    }

    static void register(IEventBus bus) {
        // Blue's floating blocks are never saved for real: drop leftovers (after a crash) as they load.
        bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            if (e.loadedFromDisk() && e.getEntity().entityTags().contains(com.jjkfruits.gojo.tech.BlueTask.DISPLAY_TAG)) {
                e.setCanceled(true);
            }
        });
        bus.addListener(ServerTickEvent.Post.class, GojoTasks::onServerTick);
        bus.addListener(ServerStoppingEvent.class, GojoTasks::onServerStopping);
        bus.addListener(PlayerTickEvent.Post.class, GojoEvents::onPlayerTick);
        bus.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, GojoEvents::onIncomingDamage);

        // Six Eyes: Gojo's techniques (and the shared ones) cost 25% less. Inside his own domain another 30% less.
        CursedPowers.addCostModifier((player, t) -> {
            CursedData d = CursedData.get(player);
            if (!d.hasPowers(Sorcerer.GOJO) || t.owner == Sorcerer.SUKUNA) {
                return 1.0;
            }
            Domain own = DomainManager.domainOf(player);
            return own != null && own.owner == Sorcerer.GOJO ? 0.75 * 0.7 : 0.75;
        });
        CursedPowers.addRefreshHook((player, data) -> {
            if (!data.hasPowers(Sorcerer.GOJO)) {
                // no Limitless (fruit given up, or a borrowed power ended): every Gojo toggle goes off
                data.infinity = false;
                data.blueActive = false;
                data.markDirty();
                if (data.floating) {
                    setFloating(player, data, false);
                }
            } else if (data.floating) {
                setFloating(player, data, true);
            }
        });
    }

    public static boolean wearsBlindfold(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.HEAD).is(GojoContent.BLINDFOLD.get());
    }

    /** Six Eyes sight is active: Gojo power + blindfold. */
    public static boolean sixEyesActive(Player p) {
        return CursedData.get(p).hasPowers(Sorcerer.GOJO) && wearsBlindfold(p);
    }

    /** Float lasts this long (10 s), costs no energy, and then needs {@link #FLOAT_COOLDOWN} to recover. */
    public static final int FLOAT_DURATION = 200;
    public static final int FLOAT_COOLDOWN = 600;
    /** Cooldown key: game time when the current flight ends. */
    private static final String FLOAT_TIMER = "float_timer";

    /** Infinity lasts 45 s on a full bar: it drains a full bar in 45 s on top of the normal regeneration. */
    public static final int INFINITY_SECONDS = 45;

    static float infinityDrain(CursedData data) {
        return data.maxEnergy() / (INFINITY_SECONDS * 20.0F) + CursedEvents.REGEN_PER_TICK;
    }

    static void setFloating(ServerPlayer player, CursedData data, boolean on) {
        boolean was = data.floating;
        data.floating = on;
        data.markDirty();
        long now = player.level().getGameTime();
        if (on) {
            data.setCooldown(FLOAT_TIMER, now, FLOAT_DURATION);
        } else if (was) {
            data.setCooldown(GojoTechniques.FLOAT.id, now, FLOAT_COOLDOWN);
        }
        boolean creativeLike = player.isCreative() || player.isSpectator();
        if (on) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            FX.ring((ServerLevel) player.level(), FX.dust(FX.LIGHT_BLUE, 1.0F), player.position(), 1.2, 24);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.6F, 1.6F);
        } else if (!creativeLike) {
            player.getAbilities().mayfly = false;
            player.getAbilities().flying = false;
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false, true));
        }
        player.onUpdateAbilities();
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.hasPowers(Sorcerer.GOJO)) {
            return;
        }
        ServerLevel level = (ServerLevel) player.level();
        boolean creative = player.isCreative();

        if (data.floating) {
            if (!creative && !data.onCooldown(FLOAT_TIMER, level.getGameTime())) {
                setFloating(player, data, false);
                player.sendOverlayMessage(Component.literal("Float ended (10 s)").withStyle(ChatFormatting.GRAY));
            } else {
                if (!player.getAbilities().mayfly) {
                    player.getAbilities().mayfly = true;
                    player.onUpdateAbilities();
                }
                if (player.getAbilities().flying && player.tickCount % 3 == 0) {
                    FX.point(level, FX.dust(FX.LIGHT_BLUE, 0.6F), player.position().add((level.getRandom().nextDouble() - 0.5) * 0.6, 0, (level.getRandom().nextDouble() - 0.5) * 0.6));
                }
            }
        }

        if (data.infinity) {
            Domain trap = DomainManager.trappingDomain(player);
            boolean neutralised = trap != null && !trap.isCaster(player);
            if (!creative && !data.trySpend(infinityDrain(data))) {
                data.infinity = false;
                data.markDirty();
                player.sendOverlayMessage(Component.literal("Out of cursed energy: Infinity dropped!").withStyle(ChatFormatting.RED));
            } else if (!neutralised) {
                infinityField(level, player, data);
            }
        }

        // Six Eyes (blindfold on): see in the dark, see everything around you glowing through walls (client side).
        if (wearsBlindfold(player) && player.tickCount % 40 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, false, false, false));
        }
    }

    /** Projectiles slow to a crawl as they approach; mobs can't touch you. */
    private static void infinityField(ServerLevel level, ServerPlayer player, CursedData data) {
        Vec3 center = player.position().add(0, player.getBbHeight() / 2, 0);
        AABB box = player.getBoundingBox().inflate(INFINITY_RADIUS);
        for (Entity e : level.getEntities(player, box, e -> e.isAlive() && !e.isSpectator())) {
            Vec3 rel = center.subtract(e.position());
            double dist = rel.length();
            if (e instanceof Projectile proj) {
                if (proj.getOwner() == player) {
                    continue;
                }
                Vec3 v = proj.getDeltaMovement();
                // only slow things coming towards Gojo
                if (v.dot(rel) > 0 || v.lengthSqr() < 0.01) {
                    double f = Math.max(0.0, (dist - 1.2) / INFINITY_RADIUS);
                    proj.setDeltaMovement(v.scale(0.05 + 0.25 * f));
                    proj.hurtMarked = true;
                    if (player.tickCount % 2 == 0) {
                        FX.ring(level, FX.dust(FX.LIGHT_BLUE, 0.5F), proj.position(), v.lengthSqr() > 1.0E-4 ? v : rel, 0.4, 8, player.tickCount * 0.3);
                    }
                }
            } else if (e instanceof Mob mob && dist < 1.4) {
                Vec3 away = rel.scale(-1).normalize();
                mob.setDeltaMovement(away.x * 0.35, mob.getDeltaMovement().y, away.z * 0.35);
                mob.hurtMarked = true;
            }
        }
    }

    /**
     * Infinity blocks damage that comes from another entity (melee, projectiles, techniques, explosions).
     * It does not block damage types in jjkfruits:bypasses_infinity (Hollow Purple, World Cutting Slash,
     * domain sure-hits, void, starvation...) and it stops working while trapped in someone else's domain.
     * Each blocked hit costs energy; if there isn't enough, Infinity breaks.
     */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.hasPowers(Sorcerer.GOJO) || !data.infinity) {
            return;
        }
        DamageSource src = event.getSource();
        if (src.is(CursedPowers.BYPASSES_INFINITY) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        boolean fromSomething = src.getEntity() != null || src.getDirectEntity() != null || src.is(DamageTypeTags.IS_EXPLOSION) || src.is(DamageTypeTags.IS_PROJECTILE);
        if (!fromSomething || src.getEntity() == player) {
            return;
        }
        Domain trap = DomainManager.trappingDomain(player);
        if (trap != null && !trap.isCaster(player)) {
            return; // sure-hit: the domain neutralises Infinity
        }
        event.setCanceled(true);
        ServerLevel level = (ServerLevel) player.level();
        Entity attacker = src.getDirectEntity() != null ? src.getDirectEntity() : src.getEntity();
        Vec3 c = player.position().add(0, 1, 0);
        Vec3 dir = attacker != null ? attacker.position().add(0, attacker.getBbHeight() / 2, 0).subtract(c).normalize() : player.getLookAngle();
        Vec3 ripple = c.add(dir.scale(0.9));
        FX.ring(level, FX.dust(FX.LIGHT_BLUE, 0.7F), ripple, dir, 0.6, 14, 0);
        FX.ring(level, FX.dust(FX.WHITE, 0.5F), ripple, dir, 0.3, 8, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 1.0F, 1.8F);
        if (attacker instanceof LivingEntity le && attacker.distanceTo(player) < 4.0) {
            le.knockback(0.5, -dir.x, -dir.z);
        }
    }
}
