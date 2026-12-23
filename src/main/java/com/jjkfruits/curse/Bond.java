package com.jjkfruits.curse;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.quest.Parties;
import com.jjkfruits.summons.entity.SummonBase;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A curse that obeys a player: whom it fights, how it keeps up, when it is gone. Server side. */
public final class Bond {
    private static final double SIGHT = 20.0;
    private static final double FOLLOW = 7.0;
    /** Close enough to the master to stand still. */
    private static final double HEEL = 3.5;
    private static final double TELEPORT = 28.0;
    /** Ticks after which the master's last blow no longer counts as an order. */
    private static final int ORDER = 200;

    private final CurseBase curse;
    private final UUID master;

    Bond(CurseBase curse, ServerPlayer master) {
        this.curse = curse;
        this.master = master.getUUID();
    }

    @Nullable ServerPlayer master() {
        return this.curse.level() instanceof ServerLevel level ? level.getServer().getPlayerList().getPlayer(this.master) : null;
    }

    /**
     * Whom a player's curses and ink may hurt: never the player, their party, or what belongs to either; other players
     * and their helpers only where players may fight.
     */
    public static boolean mayHarm(ServerPlayer m, LivingEntity e) {
        if (e instanceof Player p) {
            return p != m && m.canHarmPlayer(p) && !Parties.get(m.level().getServer()).members(m.getUUID()).contains(p.getUUID());
        }
        LivingEntity owner = switch (e) {
            case CurseBase c -> c.master();
            case SummonBase s -> s.hostileToOwner() ? null : s.getOwner(); // an untamed one is nobody's
            case OwnableEntity o -> o.getOwner();
            default -> null;
        };
        return owner == null || owner == e || mayHarm(m, owner);
    }

    /** A free place to stand next to the master, first in direction {@code dir}; the master's own place if there is none. */
    public static Vec3 beside(CurseBase curse, ServerPlayer master, Vec3 dir) {
        double away = 1.4 + curse.getBbWidth() / 2;
        for (int i = 0; i < 8; i++) {
            // to the left and right in turn, ever further round
            Vec3 at = master.position().add(dir.yRot((i + 1) / 2 * (i % 2 == 0 ? 0.785F : -0.785F)).scale(away));
            for (int dy : new int[] {0, 1, -1, 2, -2}) {
                Vec3 spot = new Vec3(at.x, Math.floor(master.getY() + 0.01) + dy, at.z);
                AABB box = curse.getDimensions(curse.getPose()).makeBoundingBox(spot);
                if (master.level().noCollision(curse, box) && !master.level().noCollision(curse, box.move(0, -0.6, 0).setMaxY(spot.y))
                    && DomainManager.canTeleport(master, spot)) {
                    return spot;
                }
            }
        }
        return master.position();
    }

    boolean mayAttack(LivingEntity e) {
        ServerPlayer m = master();
        return m != null && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && mayHarm(m, e);
    }

    /** Monsters, but not the peaceful kind (endermen, piglins) before they are angry. */
    boolean isPrey(LivingEntity e) {
        return e instanceof Enemy && !(e instanceof CurseBase c && c.isBound()) && !(e instanceof NeutralMob && e instanceof Mob mob && mob.getTarget() == null) && mayAttack(e);
    }

    /** False when the master is gone and the curse with them. */
    boolean tick() {
        ServerPlayer m = master();
        if (m == null || !m.isAlive() || m.level() != this.curse.level()) {
            this.curse.discard();
            return false;
        }
        double d = this.curse.distanceToSqr(m);
        if (d > TELEPORT * TELEPORT) {
            // a barrier between them holds the curse as it would hold anyone
            if (this.curse.tickCount % 10 == 0 && DomainManager.canTeleport(this.curse, m.position())) {
                Vec3 to = beside(this.curse, m, Vec3.directionFromRotation(0, m.getYRot()).reverse());
                this.curse.teleportTo(to.x, to.y, to.z);
                this.curse.getNavigation().stop();
                this.curse.setTarget(null);
            }
        } else if (this.curse.tickCount % 10 == 0) {
            this.curse.setTarget(choose(m));
            if (this.curse.getTarget() == null) {
                if (d > FOLLOW * FOLLOW) {
                    this.curse.getNavigation().moveTo(m, 1.2);
                } else if (d < HEEL * HEEL) {
                    this.curse.getNavigation().stop();
                }
            }
        }
        return true;
    }

    /** What hurt the master, what the master hits, the fight it is in, then the nearest monster. */
    private @Nullable LivingEntity choose(ServerPlayer m) {
        LivingEntity order = m.tickCount - m.getLastHurtMobTimestamp() < ORDER ? m.getLastHurtMob() : null;
        for (LivingEntity e : new LivingEntity[] {m.getLastHurtByMob(), order, this.curse.getTarget()}) {
            if (e != null && e.isAlive() && e.level() == m.level() && e.distanceToSqr(m) < SIGHT * SIGHT && this.curse.canAttack(e)) {
                return e;
            }
        }
        LivingEntity best = null;
        for (LivingEntity e : m.level().getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(SIGHT * 0.7),
            e -> this.curse.isPrey(e) && this.curse.canAttack(e) && (this.curse.hasLineOfSight(e) || m.hasLineOfSight(e)))) {
            if (best == null || e.distanceToSqr(this.curse) < best.distanceToSqr(this.curse)) {
                best = e;
            }
        }
        return best;
    }
}
