package com.jjkfruits.world.campus;

import com.jjkfruits.world.Blueprint;
import com.jjkfruits.world.Canvas;

import net.minecraft.world.phys.Vec3;

/** Kagaribi Academy: a hidden school for sorcerers on the terraces of a wooded mountain. North is up the slope. */
public final class CampusBlueprint implements Blueprint {
    @Override
    public Canvas draw() {
        Canvas c = new Canvas(160, 96, 176);
        Pen p = new Pen(c);
        Terrain terrain = new Terrain(p);
        terrain.draw();
        new Grounds(p).draw();
        new Approach(p).draw();
        new MainHall(p).draw();
        new SchoolWing(p).draw();
        new Dormitory(p).draw();
        new Archive(p).draw();
        new TrainingYard(p).draw();
        new WatchTower(p).draw();
        terrain.plant();
        Joiner.join(c);
        return c;
    }

    @Override
    public Vec3 arrival() {
        return new Vec3(80.5, Terrain.PLAZA + 1, 156.5);
    }

    @Override
    public float arrivalYaw() {
        return 180;
    }
}
