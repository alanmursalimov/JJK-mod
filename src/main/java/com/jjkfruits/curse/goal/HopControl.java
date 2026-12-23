package com.jjkfruits.curse.goal;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Moves in heavy hops along the normal walking path instead of walking. */
public class HopControl extends MoveControl {
    private final Runnable onHop;
    private int rest;
    private Vec3 lastHop = Vec3.ZERO;

    public HopControl(Mob mob, Runnable onHop) {
        super(mob);
        this.onHop = onHop;
    }

    @Override
    public void tick() {
        if (this.mob.isInLiquid()) {
            super.tick();
            return;
        }
        boolean wants = this.operation == Operation.MOVE_TO;
        this.operation = Operation.WAIT;
        this.mob.setZza(0.0F);
        this.mob.setSpeed(0.0F);
        if (!this.mob.onGround()) {
            return;
        }
        if (this.rest > 0) {
            this.rest--;
        }
        if (!wants) {
            return;
        }
        Vec3 pos = this.mob.position();
        // Aim two path points ahead for longer hops, unless the last hop got nowhere (a corner is in the way).
        Vec3 aim = new Vec3(this.wantedX, this.wantedY, this.wantedZ);
        Path path = this.mob.getNavigation().getPath();
        if (path != null && !path.isDone() && pos.distanceToSqr(this.lastHop) > 0.4) {
            Vec3 ahead = path.getEntityPosAtNode(this.mob, Math.min(path.getNextNodeIndex() + 2, path.getNodeCount() - 1));
            if (Math.abs(ahead.y - pos.y) < 0.6) {
                aim = ahead;
            }
        }
        Vec3 d = aim.subtract(pos).horizontal();
        double dist = d.length();
        if (dist < 0.05) {
            return;
        }
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F, 60.0F));
        if (this.rest <= 0) {
            double power = Mth.clamp(dist * 0.24, 0.16, 0.35 + 0.3 * this.speedModifier);
            double up = aim.y - pos.y > 0.6 ? 0.5 : 0.34;
            this.mob.setDeltaMovement(d.x / dist * power, up, d.z / dist * power);
            this.mob.needsSync = true;
            this.rest = 4 + this.mob.getRandom().nextInt(3);
            this.lastHop = pos;
            this.onHop.run();
        }
    }
}
