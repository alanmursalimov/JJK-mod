package com.jjkfruits.chars.mahito;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.domain.Domain;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.summons.entity.SummonBase;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Domain Expansion: Self-Embodiment of Perfection. A closed hall of grey flesh. Giant grey hands rise around every
 * soul trapped inside and open one by one; after a 5 s window they close over the victim, its shape twists
 * violently and the body bursts (see {@link FleshHands}). The burst is heavy but armor-reducible damage, not an
 * instant kill.
 *
 * Escapes during the window: cast your own domain (win the clash and Mahito's domain shatters for everyone; even a
 * lost clash shields your own soul), raise Infinity, or kill Mahito (the domain closes with its caster).
 * Immune: Gojo fruit owners (Infinity: the hands never reach them) and Sukuna fruit owners (Sukuna's soul knows
 * its own shape).
 */
public final class FleshDomain extends Domain {
    public static final int RADIUS = 14;
    public static final int DURATION = 20 * 15;
    /** Each victim's window before the hands close (5 s). */
    public static final int COUNTDOWN = 20 * 5;
    /**
     * Damage of the burst, reduced by armor and Protection (type jjkfruits:mahito_burst, no difficulty scaling).
     * Calibrated on full Diamond with Protection IV on every piece (armor 20, toughness 8, EPF 16):
     * armor: effective = clamp(20 - D / (2 + 8 / 4), 4, 20) = 20 - D / 4, damage after armor D * (1 - effective / 25);
     * Protection: * (1 - 16 / 25) = * 0.36. Wanting 18 of 20 HP (one heart left): D * (0.2 + D / 100) = 50,
     * D = 61.4. Netherite + Prot IV keeps about 2.5 hearts; Diamond without enchantments, iron or less dies.
     */
    public static final float BURST_DAMAGE = 61.4F;
    /** Hands are built for at most this many victims at once (others still burst, with particles only). */
    public static final int MAX_HAND_VICTIMS = 10;
    /** Once every soul inside is dealt with, the domain crumbles after this many ticks. */
    public static final int RELEASE_AFTER = 40;

    private final Map<UUID, FleshHands> victims = new LinkedHashMap<>();
    private final Set<UUID> resolved = new HashSet<>();
    private int idleSince = -1;

    private FleshDomain(ServerLevel level, ServerPlayer caster) {
        super(level, caster, Sorcerer.MAHITO, RADIUS, DURATION);
    }

    static boolean cast(ServerPlayer player) {
        DomainManager.Result r = DomainManager.open(new FleshDomain((ServerLevel) player.level(), player));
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
        return Component.translatable("domain.jjkfruits.self_embodiment");
    }

    @Override
    protected BlockState shellState(BlockPos pos) {
        return MahitoContent.FLESH_BARRIER.get().defaultBlockState();
    }

    @Override
    protected BlockState floorState(BlockPos pos) {
        return MahitoContent.FLESH_FLOOR.get().defaultBlockState();
    }

    @Override
    protected void onOpened() {
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 2.5F, 0.5F);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.AMBIENT, 2.0F, 0.6F);
        FX.flashAround(this.level, this.centerVec, this.radius + 20, 0x6E4A4A, 0.7F, 16);
        FX.shakeAround(this.level, this.centerVec, this.radius + 20, 0.5F, 14);
    }

    @Override
    protected void tickEffects() {
        ambience();
        if (!isBuilt()) {
            return;
        }
        LivingEntity caster = caster();
        if (caster == null) {
            return;
        }
        forEachVictim(e -> {
            UUID id = e.getUUID();
            if (this.victims.containsKey(id) || this.resolved.contains(id) || !canBeTouched(caster, e)) {
                return;
            }
            if (immune(caster, e)) {
                this.resolved.add(id);
                return;
            }
            this.victims.put(id, new FleshHands(this, e, this.victims.size() < MAX_HAND_VICTIMS));
        });

        int soonest = -1;
        int waiting = 0;
        for (Iterator<Map.Entry<UUID, FleshHands>> it = this.victims.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, FleshHands> entry = it.next();
            FleshHands hands = entry.getValue();
            LivingEntity e = this.level.getEntity(entry.getKey()) instanceof LivingEntity l ? l : null;
            boolean going = e != null && hands.tick(e, caster);
            if (!going) {
                if (e == null) {
                    hands.cleanup(null);
                }
                it.remove();
                this.resolved.add(entry.getKey());
                continue;
            }
            int left = hands.secondsLeft();
            if (left >= 0) {
                waiting++;
                soonest = soonest < 0 ? left : Math.min(soonest, left);
            }
        }
        if (caster instanceof ServerPlayer mahito && waiting > 0 && this.age % 10 == 0) {
            mahito.sendOverlayMessage(Component.translatable("message.jjkfruits.flesh_countdown_caster", soonest, waiting).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        }

        // every soul dealt with: the domain has done its work and crumbles
        if (this.victims.isEmpty() && !this.resolved.isEmpty()) {
            if (this.idleSince < 0) {
                this.idleSince = this.age;
            } else if (this.age - this.idleSince >= RELEASE_AFTER) {
                DomainManager.release(this, false);
            }
        } else {
            this.idleSince = -1;
        }
    }

    /** Mahito's own transfigured humans and other summons, and armor stands, are left alone. */
    private static boolean canBeTouched(LivingEntity caster, LivingEntity e) {
        return !(e instanceof ArmorStand) && !(e instanceof SummonBase s && s.isOwnedBy(caster));
    }

    /** Gojo (Infinity: the hands never reach him) and Sukuna (his soul knows its own shape) are not affected. */
    private boolean immune(LivingEntity caster, LivingEntity e) {
        if (!(e instanceof ServerPlayer p)) {
            return false;
        }
        CursedData data = CursedData.get(p);
        String key;
        int color;
        if (data.hasPowers(Sorcerer.SUKUNA)) {
            key = "message.jjkfruits.flesh_immune_sukuna";
            color = Sorcerer.SUKUNA.color;
        } else if (data.hasPowers(Sorcerer.GOJO)) {
            key = "message.jjkfruits.flesh_immune_gojo";
            color = Sorcerer.GOJO.color;
        } else {
            return false;
        }
        p.sendSystemMessage(Component.translatable(key).withColor(color));
        p.sendOverlayMessage(Component.translatable(key).withColor(color));
        if (caster instanceof ServerPlayer mahito) {
            mahito.sendOverlayMessage(Component.translatable("message.jjkfruits.flesh_immune_caster", p.getDisplayName()).withStyle(ChatFormatting.RED));
        }
        Vec3 c = p.position().add(0, 1.0, 0);
        FX.sphere(this.level, FX.dust(color, 1.2F), c, 1.6, 60, false);
        this.level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 1.4F);
        return true;
    }

    /** The hall of flesh: pale and dark dust drifting over the floor, souls seeping up. */
    private void ambience() {
        for (int i = 0; i < 3; i++) {
            Vec3 p = this.centerVec.add(rand() * this.radius * 0.8, Math.abs(rand()) * 0.5, rand() * this.radius * 0.8);
            FX.point(this.level, FX.dust(i % 2 == 0 ? 0xB4B0AE : 0x4A3434, 1.0F), p);
        }
        if (this.age % 10 == 0) {
            Vec3 p = this.centerVec.add(rand() * this.radius * 0.7, 0.2, rand() * this.radius * 0.7);
            FX.point(this.level, ParticleTypes.SCULK_SOUL, p);
        }
        if (this.age % 40 == 0) {
            this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SOUL_SAND_STEP, SoundSource.AMBIENT, 1.5F, 0.6F);
        }
    }

    private double rand() {
        return this.level.getRandom().nextDouble() * 2 - 1;
    }

    @Override
    protected void onClosed() {
        // the caster died or left, a clash shattered the domain, or it simply ended: everyone still held is freed
        for (Map.Entry<UUID, FleshHands> entry : this.victims.entrySet()) {
            entry.getValue().cleanup(this.level.getEntity(entry.getKey()) instanceof LivingEntity l ? l : null);
        }
        this.victims.clear();
        FX.explode(this.level, FX.dust(0x6E4A4A, 2.0F), this.centerVec.add(0, 2, 0), 80, 0.9);
        this.level.playSound(null, this.centerVec.x, this.centerVec.y, this.centerVec.z, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 2.0F, 0.6F);
    }
}
