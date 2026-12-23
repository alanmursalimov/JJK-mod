package com.jjkfruits.boss.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;

/** The boxes of one texture by name: place on the sheet and size. The big models use the same box in several places. */
final class Boxes {
    private final Map<String, int[]> boxes = new HashMap<>();

    Boxes box(String name, int u, int v, int w, int h, int d) {
        this.boxes.put(name, new int[] {u, v, w, h, d});
        return this;
    }

    CubeListBuilder add(CubeListBuilder to, String name, float x, float y, float z, float grow, boolean mirror) {
        int[] b = this.boxes.get(name);
        return to.texOffs(b[0], b[1]).mirror(mirror).addBox(x, y, z, b[2], b[3], b[4], new CubeDeformation(grow));
    }

    CubeListBuilder add(CubeListBuilder to, String name, float x, float y, float z) {
        return this.add(to, name, x, y, z, 0.0F, false);
    }

    CubeListBuilder one(String name, float x, float y, float z) {
        return this.add(CubeListBuilder.create(), name, x, y, z);
    }

    /** Hangs from its origin: centred, reaching down. */
    CubeListBuilder hang(String name, boolean mirror) {
        return this.hang(name, 0.0F, mirror);
    }

    CubeListBuilder hang(String name, float grow, boolean mirror) {
        int[] b = this.boxes.get(name);
        return this.add(CubeListBuilder.create(), name, -b[2] / 2.0F, 0, -b[4] / 2.0F, grow, mirror);
    }
}
