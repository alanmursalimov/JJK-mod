package com.jjkfruits.curse.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Gives the boxes of a model their places on a square texture in call order, so no offsets are kept by hand. A part
 * name starts with its material ("tooth_3"); boxes of one material and size share a place. The textures are painted to
 * these places: reordering boxes means painting again.
 */
final class Skin {
    private final int size;
    private final Map<String, int[]> places = new HashMap<>();
    /** Rows: top, height, used width. */
    private final List<int[]> rows = new ArrayList<>();
    private int bottom;

    Skin(int size) {
        this.size = size;
    }

    /** A child part with one box. */
    PartDefinition part(PartDefinition parent, String name, float x, float y, float z, int w, int h, int d, PartPose pose) {
        String material = name.split("_")[0];
        int[] at = this.places.computeIfAbsent(material + " " + w + " " + h + " " + d, k -> this.place(2 * (w + d), h + d));
        return parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(at[0], at[1]).addBox(x, y, z, w, h, d), pose);
    }

    /** A part that only turns its children. */
    static PartDefinition joint(PartDefinition parent, String name, PartPose pose) {
        return parent.addOrReplaceChild(name, CubeListBuilder.create(), pose);
    }

    /** The children name_0 to name_(n-1). */
    static ModelPart[] all(ModelPart parent, String name, int n) {
        ModelPart[] out = new ModelPart[n];
        for (int i = 0; i < n; i++) {
            out[i] = parent.getChild(name + "_" + i);
        }
        return out;
    }

    /** The lowest row it fits in, else a new row. */
    private int[] place(int w, int h) {
        int[] best = null;
        for (int[] row : this.rows) {
            if (row[1] >= h && row[2] + w <= this.size && (best == null || row[1] < best[1])) {
                best = row;
            }
        }
        if (best == null || best[1] > h + 4 && this.bottom + h <= this.size) {
            if (this.bottom + h > this.size || w > this.size) {
                throw new IllegalStateException("texture " + this.size + " is full at " + w + "x" + h);
            }
            best = new int[] {this.bottom, h, 0};
            this.rows.add(best);
            this.bottom += h;
        }
        int[] at = {best[2], best[0]};
        best[2] += w;
        return at;
    }
}
