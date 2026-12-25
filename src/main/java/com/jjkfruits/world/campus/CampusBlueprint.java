package com.jjkfruits.world.campus;

import java.util.Map;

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
        return new Vec3(80.5, Terrain.COURT + 1, 98.5); // in the court, where everybody waits
    }

    @Override
    public float arrivalYaw() {
        return 180;
    }

    @Override
    public Map<String, Vec3> spots() {
        return Map.of("fire", arrival(), "ring", new Vec3(119.5, Terrain.UPPER + 1, 28.5));
    }
}
