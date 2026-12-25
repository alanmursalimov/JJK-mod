package com.jjkfruits.boss.client;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;

import com.jjkfruits.boss.Role;

import net.minecraft.core.Direction;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The bodies of everybody in the tales: one skeleton with elbows and knees, then each one's hair, clothes and weapon.
 * Texture boxes are named and packed in the order they are made (128x128 units, painted at double size); the same name
 * is the same picture. After a change here run handoff/roles/run.sh: it writes the places down for tools/skins/paint.py.
 */
final class DuelistMesh {
    static final int SIZE = 128;

    /** Name to {u, v, w, h, d}: what the painting script needs. */
    final Map<String, int[]> places = new LinkedHashMap<>();
    private int u;
    private int v;
    private int shelf;

    private PartDefinition hips;
    private PartDefinition torso;
    private PartDefinition head;
    private final PartDefinition[] arms = new PartDefinition[2];
    private final PartDefinition[] fores = new PartDefinition[2];
    private final PartDefinition[] hands = new PartDefinition[2];
    private final PartDefinition[] legs = new PartDefinition[2];
    private final PartDefinition[] shins = new PartDefinition[2];
    /** Of the torso. */
    private int w = 8;
    private int d = 4;
    private int arm = 4;
    private int upper = 6;
    private int fore = 6;

    // --- Boxes -------------------------------------------------------------------------------------------------------

    private CubeListBuilder add(CubeListBuilder b, String name, float x, float y, float z, int w, int h, int d, float grow, boolean mirror) {
        int[] at = this.places.get(name);
        if (at == null) {
            int bw = 2 * (w + d);
            if (this.u + bw > SIZE) {
                this.u = 0;
                this.v += this.shelf;
                this.shelf = 0;
            }
            if (this.v + h + d > SIZE) {
                throw new IllegalStateException("Role texture is full at " + name);
            }
            at = new int[] {this.u, this.v, w, h, d};
            this.places.put(name, at);
            this.u += bw;
            this.shelf = Math.max(this.shelf, h + d);
        } else if (at[2] != w || at[3] != h || at[4] != d) {
            throw new IllegalStateException("Another size for " + name);
        }
        b.texOffs(at[0], at[1]).mirror(mirror);
        if (w * h * d == 0) { // one face, seen from both sides: two in the same place would flicker
            return b.addBox(x, y, z, w, h, d, EnumSet.of(d == 0 ? Direction.NORTH : w == 0 ? Direction.WEST : Direction.UP));
        }
        return b.addBox(x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private CubeListBuilder box(String name, float x, float y, float z, int w, int h, int d, float grow) {
        return add(CubeListBuilder.create(), name, x, y, z, w, h, d, grow, false);
    }

    private PartDefinition part(PartDefinition parent, String name, float grow, float x, float y, float z, int w, int h, int d) {
        return parent.addOrReplaceChild(name, box(name, x, y, z, w, h, d, grow), PartPose.ZERO);
    }

    private PartDefinition joint(PartDefinition parent, String name, PartPose pose, float x, float y, float z, int w, int h, int d) {
        return parent.addOrReplaceChild(name, box(name, x, y, z, w, h, d, 0), pose);
    }

    /** Two parts with one picture, the left one mirrored. */
    private PartDefinition side(PartDefinition parent, String name, int side, PartPose pose, float x, float y, float z, int w, int h, int d, float grow) {
        return parent.addOrReplaceChild((side == 0 ? "right_" : "left_") + name,
            add(CubeListBuilder.create(), name, side == 0 ? x : -x - w, y, z, w, h, d, grow, side == 1), pose);
    }

    private static PartPose at(float x, float y, float z) {
        return PartPose.offset(x, y, z);
    }

    private static PartPose at(float x, float y, float z, float xRot, float yRot, float zRot) {
        return PartPose.offsetAndRotation(x, y, z, xRot, yRot, zRot);
    }

    // --- Body --------------------------------------------------------------------------------------------------------

    static LayerDefinition create(Role role) {
        return new DuelistMesh().build(role);
    }

    LayerDefinition build(Role role) {
        switch (role) {
            case TETSU -> size(11, 6, 5, 6, 6);
            case SILT -> size(11, 6, 5, 7, 7);
            case HOLLOW_KING -> size(10, 5, 5, 6, 6);
            case TALLOW, MARROW -> size(9, 5, 4, 6, 6);
            case ROKU, RAILMAN, SABLE -> size(9, 4, 4, 6, 6);
            case PAPER_EATER -> size(8, 4, 3, 7, 8);
            case HUSK -> size(8, 4, 3, 6, 7);
            case BENI, SORA, YUNO, KOYOMI -> size(8, 4, 3, 6, 6);
            case GLASS, RIME, MOTH_MOTHER -> size(7, 4, 3, 6, 6);
            default -> { }
        }
        MeshDefinition mesh = new MeshDefinition();
        // the rig turns the whole body around its middle, for leaps and falls
        PartDefinition rig = mesh.getRoot().addOrReplaceChild("rig", CubeListBuilder.create(), at(0, 12, 0));
        this.hips = rig.addOrReplaceChild("hips", CubeListBuilder.create(), PartPose.ZERO);
        this.torso = part(this.hips, "torso", 0, -this.w / 2.0F, -12, -this.d / 2.0F, this.w, 12, this.d);
        this.head = joint(this.torso, "head", at(0, -12, 0), -4, -8, -4, 8, 8, 8);
        float shoulder = this.w / 2.0F + this.arm / 2.0F;
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "right_" : "left_";
            float s = i == 0 ? -1 : 1;
            this.arms[i] = joint(this.torso, side + "arm", at(s * shoulder, -10, 0), -this.arm / 2.0F, -2, -2, this.arm, this.upper, 4);
            this.fores[i] = this.arms[i].addOrReplaceChild(side + "fore",
                box(side + "fore", -this.arm / 2.0F, 0, -2, this.arm, this.fore, 4, -0.05F), at(0, this.upper - 2, 0));
            this.hands[i] = this.fores[i].addOrReplaceChild(side + "hand", CubeListBuilder.create(), at(0, this.fore - 1.2F, 0));
            float apart = Math.min(this.w / 4.0F, 2.5F);
            this.legs[i] = side(this.hips, "leg", i, at(s * apart, 0, 0), -2, 0, -2, 4, 6, 4, 0);
            this.shins[i] = side(this.legs[i], "shin", i, at(0, 6, 0), -2, 0, -2, 4, 6, 4, -0.05F);
            // the shoe turns at the sole so that it can stay flat in a crouch
            side(this.shins[i], "shoe", i, at(0, 6, 0), -2, -2, -3, 4, 2, 5, 0.12F);
        }
        dress(role);
        return LayerDefinition.create(mesh, SIZE, SIZE);
    }

    private void size(int w, int d, int arm, int upper, int fore) {
        this.w = w;
        this.d = d;
        this.arm = arm;
        this.upper = upper;
        this.fore = fore;
    }

    // --- Pieces many of them wear ------------------------------------------------------------------------------------

    private void hair(float grow) {
        part(this.head, "hair", grow, -4, -8, -4, 8, 8, 8);
    }

    /** A jacket with a hem over the hips. */
    private void jacket(float grow) {
        part(this.torso, "jacket", grow, -this.w / 2.0F, -12, -this.d / 2.0F, this.w, 12, this.d);
        part(this.hips, "hem", grow + 0.05F, -this.w / 2.0F, -0.2F, -this.d / 2.0F, this.w, 2, this.d);
    }

    private void collar(int h) {
        part(this.torso, "collar", 0.1F, -4.5F, -11.4F - h, -2.6F, 9, h, 5);
    }

    /** Cloth hanging from the hips in six pieces; each follows the leg behind it. */
    private void robe(int len) {
        float x = this.w / 4.0F;
        float z = this.d / 2.0F + 0.55F;
        int wide = this.w / 2 + 1;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1;
            side(this.hips, "front", i, at(s * x, -0.8F, -z), -wide / 2.0F, 0, -0.5F, wide, len, 1, 0);
            side(this.hips, "tail", i, at(s * x, -0.8F, z), -wide / 2.0F, 0, -0.5F, wide, len, 1, 0);
            side(this.hips, "flank", i, at(s * (this.w / 2.0F + 0.5F), -0.8F, 0), -0.5F, 0, -this.d / 2.0F - 0.5F, 1, len, this.d + 1, 0);
        }
    }

    private void sleeves(int w, int h, int d) {
        for (int i = 0; i < 2; i++) {
            side(this.fores[i], "sleeve", i, PartPose.ZERO, -w / 2.0F, this.fore - h - 0.8F, -d / 2.0F, w, h, d, 0);
        }
    }

    private void belt() {
        part(this.torso, "belt", 0.5F, -this.w / 2.0F, -2, -this.d / 2.0F, this.w, 2, this.d);
    }

    private void fringe(int h) {
        part(this.head, "fringe", 0.1F, -4.5F, -8.6F, -4.9F, 9, h, 1);
    }

    /** A plain skull cap of cloth, wool or hair over the upper half of the head. */
    private void cap(String name, int h, float grow) {
        part(this.head, name, grow, -4, -8.2F, -4, 8, h, 8);
    }

    private void hoodDown() {
        joint(this.torso, "hood", at(0, -12.6F, 2.4F, 0.2F, 0, 0), -4, -0.6F, -0.6F, 8, 5, 3);
    }

    private void glasses() {
        part(this.head, "glasses", 0, -4.5F, -5, -4.75F, 9, 3, 0);
        part(this.head, "temples", 0, -4.45F, -4.6F, -4.7F, 9, 1, 5);
    }

    /** Flat pieces with one picture: {x, y, z, pitch, yaw, roll} each. */
    private void scatter(PartDefinition parent, String name, int w, int h, int d, float[][] at) {
        for (int i = 0; i < at.length; i++) {
            float[] p = at[i];
            parent.addOrReplaceChild(name + "_" + i, add(CubeListBuilder.create(), name, -w / 2.0F, 0, -d / 2.0F, w, h, d, 0, i % 2 == 1), at(p[0], p[1], p[2], p[3], p[4], p[5]));
        }
    }

    // --- Weapons: they point forward from a hanging hand ---------------------------------------------------------------

    private PartDefinition weapon(int hand, CubeListBuilder b) {
        return this.hands[hand].addOrReplaceChild((hand == 0 ? "right_" : "left_") + "weapon", b, PartPose.ZERO);
    }

    /** Pieces that hang on each other: rope_0 in the hand to rope_3. */
    private PartDefinition rope(String name, int w, int len) {
        PartDefinition p = weapon(0, box("grip", -0.5F, -1, -1, 1, 2, 2, 0.4F));
        for (int i = 0; i < 4; i++) {
            p = p.addOrReplaceChild("rope_" + i, box(name, -w / 2.0F, -0.5F, -len, w, 1, len, 0), at(0, 0, i == 0 ? -0.5F : 0.4F - len));
        }
        return p;
    }

    private CubeListBuilder pole() {
        CubeListBuilder b = box("pole", -0.5F, -0.5F, -16, 1, 1, 16, 0);
        return add(b, "pole", -0.5F, -0.5F, 0, 1, 1, 16, 0, false);
    }

    // --- One after the other -----------------------------------------------------------------------------------------

    private void dress(Role role) {
        switch (role) {
            case HARU -> {
                hair(0.3F);
                cap("cap", 3, 0.55F);
                part(this.head, "brim", 0, -2.5F, -6.6F, 4.4F, 5, 1, 3); // worn back to front
                jacket(0.25F);
                part(this.torso, "cape_top", 0.35F, -6, -12.3F, -3, 12, 4, 6);
                joint(this.torso, "cape_back", at(0, -11.6F, 3.1F), -5.5F, 0, -0.5F, 11, 15, 1);
                hoodDown();
                joint(this.hips, "bag", at(4.3F, -2.5F, 0.5F, 0, 0, -0.08F), 0, 0, -3.5F, 3, 6, 7);
                rope("chain", 2, 5);
            }
            case TETSU -> {
                cap("kerchief", 4, 0.45F);
                joint(this.head, "knot", at(0, -5, 4.6F), -2, -1, 0, 4, 2, 2);
                joint(this.head, "knot_tail", at(0.5F, -4.4F, 5.4F, 0.35F, 0, -0.15F), -1, 0, -0.5F, 2, 6, 1);
                part(this.torso, "belly", 0, -4.5F, -7, -4.2F, 9, 7, 2);
                part(this.torso, "bib", 0, -4, -10.5F, -4.6F, 8, 11, 1);
                joint(this.hips, "apron", at(0, -0.2F, -4.2F), -5.5F, 0, -0.5F, 11, 10, 1);
                belt();
                part(this.torso, "bow", 0, -2.5F, -2.8F, 3.4F, 5, 3, 1);
                CubeListBuilder b = pole();
                add(b, "peel", -4, -0.5F, -28, 8, 1, 13, 0, false);
                weapon(0, b);
            }
            case BENI -> {
                hair(0.4F);
                fringe(3);
                part(this.head, "band", 0.7F, -4, -6.6F, -4, 8, 1, 8);
                for (int i = 0; i < 2; i++) {
                    side(this.head, "bun", i, at(i == 0 ? -3.7F : 3.7F, -8.2F, 1.4F, 0, 0, i == 0 ? -0.35F : 0.35F), -2, -3, -2, 4, 4, 4, 0.1F);
                }
                jacket(0.45F);
                belt();
                robe(4);
                sleeves(5, 4, 6);
                // the drum on her back
                PartDefinition drum = joint(this.torso, "drum", at(0, -6.5F, 5.2F, 0, 0, 0.25F), -4, -4, -2.5F, 8, 8, 5);
                part(drum, "drum_rim", 0.35F, -4, -4, -2.8F, 8, 8, 1);
                drum.addOrReplaceChild("drum_rim_2", box("drum_rim", -4, -4, 1.8F, 8, 8, 1, 0.35F), PartPose.ZERO);
                for (int i = 0; i < 2; i++) {
                    CubeListBuilder b = box("stick", -0.5F, -0.5F, -10, 1, 1, 12, 0);
                    add(b, "stick_end", -1, -1, -11, 2, 2, 2, -0.1F, false);
                    weapon(i, b);
                }
            }
            case KOYOMI -> {
                hair(0.35F);
                glasses();
                PartDefinition braid = joint(this.head, "braid", at(3.6F, -1.5F, -0.5F, -0.35F, 0, -0.12F), -1, 0, -1, 2, 7, 2);
                braid.addOrReplaceChild("braid_end", box("braid_end", -1, 0, -1, 2, 6, 2, -0.15F), at(0, 6.8F, 0));
                part(this.torso, "coat", 0.4F, -4, -12, -2, 8, 12, 4);
                collar(3);
                belt();
                robe(10);
                scatter(this.torso, "leaf", 3, 3, 0, new float[][] {{-2.2F, -9.5F, -2.7F, -0.25F, 0, 0.1F}, {2.3F, -6.5F, -2.7F, -0.3F, 0, -0.15F}, {-1.4F, -8, 2.7F, 0.3F, 0, -0.1F}, {2, -10, 2.7F, 0.25F, 0, 0.12F}});
                scatter(this.hips, "leaf_low", 3, 3, 0, new float[][] {{-3, 3, -3.4F, -0.3F, 0, 0.1F}, {2.6F, 5, -3.6F, -0.35F, 0, -0.1F}, {-4.9F, 2, 0.5F, 0, 1.57F, 0.3F}, {4.9F, 4.5F, 0, 0, 1.57F, -0.3F}});
                joint(this.hips, "block", at(-3.4F, -1.5F, -3.2F, 0, 0.1F, 0.05F), -2, 0, -1, 4, 5, 2);
            }
            case NAGI -> {
                hair(0.4F);
                fringe(3);
                part(this.head, "bob", 0.3F, -4.5F, -4, -1.5F, 9, 4, 6);
                part(this.head, "goggles", 0.3F, -3.5F, -8.6F, -5.6F, 7, 3, 2);
                part(this.torso, "ring", 0, -5.5F, -13.4F, -4.5F, 11, 3, 9);
                part(this.torso, "vest", 0.3F, -4, -10, -2, 8, 8, 4);
                belt();
                for (int i = 0; i < 2; i++) {
                    side(this.torso, "tank", i, at(i == 0 ? -2.1F : 2.1F, -10, 4), -1.5F, 0, -1.5F, 3, 9, 3, 0);
                    side(this.shins[i], "boot", i, PartPose.ZERO, -2.5F, 2.5F, -2.5F, 5, 3, 5, 0);
                }
                PartDefinition hook = rope("line", 1, 5).addOrReplaceChild("hook", box("hook_shaft", -0.5F, -0.5F, -4, 1, 1, 4, 0.1F), at(0, 0, -5));
                CubeListBuilder b = box("hook_bow", -0.5F, 0, -5, 1, 4, 1, 0.1F);
                add(b, "hook_tip", -0.5F, 3, -4, 1, 1, 3, 0.1F, false);
                hook.addOrReplaceChild("hook_end", b, PartPose.ZERO);
            }
            case ROKU -> {
                hair(0.2F);
                part(this.head, "hat_low", 0, -7, -7.6F, -7, 14, 1, 14);
                part(this.head, "hat_mid", 0, -5, -9.4F, -5, 10, 2, 10);
                part(this.head, "hat_top", 0, -2.5F, -11.2F, -2.5F, 5, 2, 5);
                joint(this.head, "beard", at(0, -2, -4), -3, 0, -1, 6, 7, 2);
                part(this.torso, "coat", 0.4F, -4.5F, -12, -2, 9, 12, 4);
                belt();
                robe(8);
                CubeListBuilder b = pole();
                add(b, "paddle", -0.5F, -2.5F, -28, 1, 5, 13, 0, false);
                weapon(0, b);
            }
            case SORA -> {
                hair(0.2F);
                part(this.head, "curls", 0.3F, -4.5F, -10.4F, -4.5F, 9, 4, 8);
                jacket(0.35F);
                part(this.torso, "scarf", 0.1F, -4.5F, -13.6F, -3.2F, 9, 3, 6);
                for (int i = 0; i < 2; i++) { // two ends that the wind never lets go of
                    PartDefinition p = this.torso;
                    for (int k = 0; k < 4; k++) {
                        p = p.addOrReplaceChild("stream_" + i + k, add(CubeListBuilder.create(), k == 3 ? "stream_end" : "stream", 0, -1.5F, 0, 0, 3, 6, 0, false),
                            k == 0 ? at(i == 0 ? -1.5F : 2, -12.6F + i, 2.4F, 0.1F, i == 0 ? -0.35F : 0.3F, 0) : at(0, 0, 6));
                    }
                }
                joint(this.torso, "kite", at(0, -6.5F, 2.9F, 0, 0, 0.7854F), -6.5F, -6.5F, 0, 13, 13, 0);
                joint(this.torso, "strut", at(0, -6.5F, 3.2F), -9, -0.5F, 0, 18, 1, 1);
            }
            case YUNO -> {
                hair(0.4F);
                fringe(2);
                cap("knit", 4, 0.6F);
                part(this.head, "pompom", 0, -1.5F, -11.2F, -1.5F, 3, 3, 3);
                part(this.torso, "coat", 0.8F, -4, -12, -2, 8, 12, 4);
                collar(3);
                robe(9);
                sleeves(5, 5, 5);
                PartDefinition stick = weapon(0, box("stick", -0.5F, -0.5F, -9, 1, 1, 11, 0));
                PartDefinition lantern = joint(stick, "lantern", at(0, 0, -8.5F), -2.5F, 1.5F, -2.5F, 5, 6, 5);
                part(lantern, "lantern_top", 0, -1.5F, 0.2F, -1.5F, 3, 1, 3);
            }
            case HUSK -> {
                part(this.head, "sack", 0.4F, -4, -8, -4, 8, 9, 8);
                joint(this.head, "tuft", at(0.4F, -8.2F, 0.4F, -0.15F, 0, 0.2F), -2.5F, -4, -2.5F, 5, 4, 5);
                part(this.torso, "straw_neck", 0.2F, -4.5F, -13.2F, -3, 9, 3, 6);
                joint(this.torso, "bar", at(0, -10.6F, 2.8F, 0, 0, 0.05F), -12, -0.5F, -0.5F, 24, 1, 1);
                part(this.torso, "coat", 0.35F, -4, -12, -2, 8, 12, 4);
                belt();
                robe(7);
                for (int i = 0; i < 2; i++) {
                    side(this.fores[i], "straw_hand", i, PartPose.ZERO, -2, 5, -2.5F, 4, 5, 5, 0);
                    side(this.shins[i], "straw_foot", i, PartPose.ZERO, -2.5F, 3, -2.5F, 5, 3, 5, 0);
                }
                CubeListBuilder b = pole();
                add(b, "rake", -4, -0.5F, -17, 9, 1, 1, 0.1F, false);
                add(b, "tine", -4, 0, -17, 1, 4, 1, 0, false);
                add(b, "tine", -1.5F, 0, -17, 1, 4, 1, 0, false);
                add(b, "tine", 4, 0, -17, 1, 4, 1, 0, false);
                weapon(0, b);
            }
            case TALLOW -> {
                part(this.torso, "belly", 0, -7, -10.5F, -5.5F, 14, 11, 10);
                part(this.torso, "shoulders", 0, -5.5F, -13, -4, 11, 3, 8);
                part(this.torso, "bow_tie", 0, -2.5F, -11.4F, -6.3F, 5, 2, 1);
                part(this.head, "melt", 0.2F, -4.5F, -3, -4.5F, 9, 4, 9);
                part(this.head, "crown", 0, -3.5F, -10.5F, -3.5F, 7, 3, 7);
                part(this.head, "wick", 0, -0.5F, -13, -0.5F, 1, 3, 1);
                PartDefinition flame = joint(this.head, "flame", at(0, -12, 0), -2, -5, -2, 4, 5, 4);
                part(flame, "flame_tip", 0, -1, -9, -1, 2, 4, 2);
                part(this.hips, "pool", 0, -7.5F, -0.5F, -6, 15, 5, 11);
                scatter(this.hips, "drip", 2, 5, 1, new float[][] {{-5, 3.5F, -5.7F, 0, 0, 0}, {1, 3.5F, -5.9F, 0, 0, 0}, {5.5F, 3.5F, -5.6F, 0, 0, 0}, {-3, 3.5F, 4.9F, 0, 0, 0}, {4, 3.5F, 4.8F, 0, 0, 0}});
                for (int i = 0; i < 2; i++) {
                    side(this.fores[i], "drop", i, PartPose.ZERO, -1.5F, 5.5F, -0.5F, 3, 3, 1, 0);
                    side(this.arms[i], "roll", i, PartPose.ZERO, -2.5F, -2.5F, -2.5F, 5, 5, 5, 0.1F);
                }
            }
            case SILT -> silt();
            case MOTH_MOTHER -> {
                part(this.head, "fuzz", 0.5F, -4, -8, -4, 8, 6, 8);
                part(this.torso, "ruff", 0.2F, -5.5F, -13.6F, -4, 11, 4, 8);
                part(this.torso, "lamp", 0, -2.5F, -9.6F, -4.2F, 5, 6, 3);
                robe(11);
                for (int i = 0; i < 2; i++) {
                    float s = i == 0 ? -1 : 1;
                    side(this.head, "feeler", i, at(s * 1.8F, -7.6F, -3, 0.45F, 0, s * 0.4F), -3, -11, 0, 6, 11, 0, 0);
                    side(this.torso, "wing", i, at(s * 1.2F, -11.5F, 2.4F, 0, 0, 0), -14, -3, 0, 14, 17, 0, 0);
                    side(this.torso, "wing_low", i, at(s * 1.2F, -5, 2.9F, 0, 0, 0), -11, 0, 0, 11, 16, 0, 0);
                    side(this.fores[i], "cuff", i, PartPose.ZERO, -2, -0.5F, -2.5F, 4, 3, 5, 0.1F);
                }
            }
            case MARROW -> marrow();
            case GLASS -> {
                // a hand mirror for a face, splinters for hair
                part(this.head, "mirror", 0, -4.5F, -9.5F, -5.2F, 9, 11, 1);
                scatter(this.head, "splinter", 2, 8, 1, new float[][] {
                    {-3.5F, -5, -2, 0.1F, 0, 1.9F}, {-3, -7.5F, -2, 0.1F, 0, 2.45F}, {-1.2F, -8.5F, -1.5F, 0.15F, 0, 2.85F}, {1.2F, -8.5F, -1.5F, 0.15F, 0, -2.85F}, {3, -7.5F, -2, 0.1F, 0, -2.45F},
                    {3.5F, -5, -2, 0.1F, 0, -1.9F}, {-2.5F, -5, 3, 0.25F, 0, 0.15F}, {0, -5, 3.4F, 0.2F, 0, 0}, {2.5F, -5, 3, 0.25F, 0, -0.15F}});
                scatter(this.torso, "shoulder_splinter", 2, 6, 1, new float[][] {{-4.5F, -11, 0, 0, 0, 2.3F}, {4.5F, -11, 0, 0, 0, -2.3F}, {-4, -11, 1.5F, -0.4F, 0, 2.8F}, {4, -11, 1.5F, -0.4F, 0, -2.8F}});
                part(this.torso, "bodice", 0.25F, -3.5F, -12, -2, 7, 12, 4);
                robe(12);
                for (int i = 0; i < 2; i++) {
                    weapon(i, add(CubeListBuilder.create(), "blade", -0.5F, -1.5F, -14, 1, 3, 13, -0.1F, i == 1));
                }
            }
            case RAILMAN -> {
                part(this.head, "cage", 0.45F, -4, -8, -4, 8, 8, 8);
                part(this.head, "cap", 0, -4.5F, -11, -4.5F, 9, 3, 9);
                part(this.head, "visor", 0, -4, -8.5F, -7, 8, 1, 3);
                part(this.torso, "coat", 0.4F, -4.5F, -12, -2, 9, 12, 4);
                collar(2);
                belt();
                robe(7);
                for (int i = 0; i < 2; i++) {
                    side(this.arms[i], "epaulette", i, PartPose.ZERO, -2.5F, -2.8F, -2.5F, 5, 2, 5, 0);
                }
                joint(this.hips, "punch", at(-4.9F, -1, 0, 0, 0, 0.1F), -1, 0, -1.5F, 2, 5, 3);
                CubeListBuilder b = box("stick", -0.5F, -0.5F, -10, 1, 1, 13, 0);
                add(b, "disc", -0.5F, -4, -18, 1, 8, 8, 0, false);
                weapon(0, b);
            }
            case RIME -> {
                hair(0.35F);
                joint(this.head, "hair_back", at(0, -6, 4.2F, 0.08F, 0, 0), -4.5F, 0, -0.5F, 9, 14, 1);
                scatter(this.head, "icicle", 1, 6, 1, new float[][] {{-4.4F, -4, -2.5F, 0, 0, 0.05F}, {4.4F, -4, -2.5F, 0, 0, -0.05F}, {-4.5F, -4.5F, 0, 0, 0, 0.12F}, {4.5F, -4.5F, 0, 0, 0, -0.12F}});
                part(this.torso, "bodice", 0.2F, -3.5F, -12, -2, 7, 12, 4);
                scatter(this.torso, "crystal", 2, 6, 2, new float[][] {{-4.6F, -10.5F, 0, 0, 0, 2.2F}, {4.6F, -10.5F, 0, 0, 0, -2.2F}});
                joint(this.hips, "tutu", at(0, -1, 0), -7, 0, -6, 14, 2, 12);
                joint(this.hips, "tutu_low", at(0, 0.4F, 0), -5.5F, 0, -4.5F, 11, 4, 9);
                for (int i = 0; i < 2; i++) {
                    side(this.fores[i], "frill", i, PartPose.ZERO, -2.5F, 3, -2.5F, 5, 2, 5, 0);
                    // stands two units higher than the others because of these
                    this.shins[i].getChild(i == 0 ? "right_shoe" : "left_shoe").addOrReplaceChild("skate", box("skate", -0.5F, 0, -5, 1, 2, 10, -0.1F), PartPose.ZERO);
                }
            }
            case SQUALL -> {
                part(this.head, "hood", 0.3F, -4.5F, -9, -4.5F, 9, 10, 9);
                joint(this.head, "peak", at(0, -8.6F, 4.2F, -0.9F, 0, 0), -3, -3, -1, 6, 4, 3);
                part(this.torso, "coat", 0.9F, -4, -12, -2, 8, 12, 4);
                robe(9);
                sleeves(6, 6, 6);
                part(this.hips, "whirl", 0, -3, 1, -2, 6, 7, 4);
                for (int i = 0; i < 2; i++) {
                    side(this.shins[i], "boot", i, PartPose.ZERO, -2.5F, 0, -2.5F, 5, 5, 5, 0);
                }
            }
            case SABLE -> {
                hair(0.25F);
                part(this.head, "crest", 0.2F, -2.5F, -9.2F, -4.4F, 5, 2, 8);
                joint(this.head, "ponytail", at(0, -2, 4, 0.2F, 0, 0), -1, 0, -0.5F, 2, 8, 2);
                part(this.torso, "coat", 0.4F, -4.5F, -12, -2, 9, 12, 4);
                collar(4);
                belt();
                robe(10);
                // one sleeve of silver
                part(this.arms[1], "pauldron", 0.1F, -2.5F, -3, -3, 6, 4, 6);
                part(this.arms[1], "sleeve_up", 0.35F, -2, -2, -2, 4, 6, 4);
                part(this.fores[1], "sleeve_low", 0.35F, -2, 0, -2, 4, 5, 4);
                CubeListBuilder b = box("handle", -0.5F, -0.5F, -2.5F, 1, 1, 6, 0.1F);
                add(b, "guard", -0.5F, -2.5F, -3.5F, 1, 5, 1, 0.1F, false);
                add(b, "blade", -0.5F, -1, -21, 1, 2, 18, -0.15F, false);
                weapon(0, b);
            }
            case PAPER_EATER -> paperEater();
            case HOLLOW_KING -> hollowKing();
        }
    }

    private void silt() {
        part(this.torso, "mound", 0, -7, -13.5F, -4.5F, 14, 14, 10);
        part(this.hips, "slop", 0, -6.5F, -1, -4.5F, 13, 5, 9);
        // half a shopping trolley is stuck in its back
        PartDefinition trolley = joint(this.torso, "trolley", at(1, -12, 5, -0.35F, 0.2F, 0.25F), -5, -6, 0, 10, 9, 8);
        part(trolley, "bar", 0, -5.5F, -7, 7.5F, 11, 1, 1);
        scatter(trolley, "wheel", 1, 2, 2, new float[][] {{-3.5F, 3, 1.5F, 0, 0, 0}, {3.5F, 3, 1.5F, 0, 0, 0}});
        PartDefinition boot = joint(this.torso, "lost_boot", at(-6, -12.5F, -1, 0.2F, 0.5F, -0.45F), -1.5F, -5, -1.5F, 3, 6, 3);
        part(boot, "lost_toe", 0, -1.5F, -6.5F, -3.5F, 3, 2, 5);
        part(this.head, "brow", 0.2F, -4.5F, -8.5F, -4.6F, 9, 4, 8);
        scatter(this.head, "weed", 2, 9, 0, new float[][] {{-3, -8, -4.8F, -0.1F, 0, 0.1F}, {2.8F, -8, -4.9F, -0.1F, 0, -0.12F}, {-4.7F, -7, -1, 0, 1.4F, 0}, {4.7F, -7, 0.5F, 0, 1.6F, 0}, {0.5F, -7, 3.8F, 0.3F, 0, 0}});
        for (int i = 0; i < 2; i++) {
            side(this.fores[i], "paw", i, PartPose.ZERO, -3.5F, 2.5F, -3.5F, 7, 6, 7, 0);
        }
    }

    private void marrow() {
        // an upturned flower pot, and what grows out of it
        part(this.head, "pot", 0, -4, -12, -4, 8, 4, 8);
        part(this.head, "pot_rim", 0.2F, -4.5F, -8.6F, -4.5F, 9, 2, 9);
        joint(this.head, "roots", at(0, -1.4F, -4, 0.05F, 0, 0), -3, 0, -1, 6, 6, 2);
        part(this.torso, "bib", 0.3F, -4.5F, -12, -2.5F, 9, 12, 5);
        belt();
        robe(3);
        // a trellis of bones on his back
        part(this.torso, "spine", 0, -1, -17, 3.2F, 2, 17, 2);
        scatter(this.torso, "rib", 13, 1, 1, new float[][] {{0, -15, 3.6F, 0, 0, 0.06F}, {0, -11, 3.6F, 0, 0, -0.05F}, {0, -7, 3.6F, 0, 0, 0.04F}});
        float[][] roses = {{-6, -15, 4, 0.4F, 0.3F, 0}, {6, -16, 4, 0.2F, 0.8F, 0}, {0, -19, 4, 0, 0.4F, 0.2F}, {-6.5F, -8, 4, 0.5F, 0, 0.3F}, {6.4F, -10, 4, 0.3F, 0.5F, 0}};
        for (int i = 0; i < roses.length; i++) {
            float[] r = roses[i];
            this.torso.addOrReplaceChild("rose_" + i, box("rose", -1.5F, -1.5F, -1.5F, 3, 3, 3, 0), at(r[0], r[1], r[2], r[3], r[4], r[5]));
        }
        this.head.addOrReplaceChild("rose_hat", box("rose", -1.5F, -2.5F, -1.5F, 3, 3, 3, 0.2F), at(1.5F, -12, -1, 0.1F, 0.5F, 0.2F));
        for (int i = 0; i < 2; i++) {
            side(this.fores[i], "glove", i, PartPose.ZERO, -2.5F, 1.5F, -2.5F, 5, 5, 5, 0);
            side(this.shins[i], "boot", i, PartPose.ZERO, -2.5F, 1, -2.5F, 5, 4, 5, 0);
        }
        CubeListBuilder b = pole();
        add(b, "spade", -3, -0.5F, -26, 6, 1, 10, 0, false);
        add(b, "knuckle", -1.5F, -1, 14, 3, 2, 2, 0, false);
        weapon(0, b);
    }

    private void paperEater() {
        // an open book that bites: the upper cover stays, the lower one is the jaw
        part(this.head, "cover", 0, -5.5F, -9.5F, -7.5F, 11, 3, 12);
        part(this.head, "pages", 0, -5, -6.6F, -7, 10, 2, 11);
        PartDefinition jaw = joint(this.head, "jaw", at(0, -1.5F, 3.5F, 0.2F, 0, 0), -5.5F, 0, -11, 11, 2, 12);
        part(jaw, "teeth", 0, -5, -1.6F, -10.5F, 10, 2, 11);
        joint(jaw, "bookmark", at(1, 0.6F, -10.6F, -0.1F, 0, 0.05F), -1, 0, 0, 2, 8, 0);
        robe(12);
        part(this.torso, "wrap", 0.4F, -4, -12, -2, 8, 12, 4);
        scatter(this.torso, "strip", 3, 15, 0, new float[][] {{-4, -11.5F, 2.6F, 0.15F, 0, 0.18F}, {0, -11.5F, 2.8F, 0.2F, 0, 0}, {4, -11.5F, 2.6F, 0.15F, 0, -0.18F}, {-2.6F, -7, -2.9F, -0.1F, 0, 0.05F}, {2.8F, -9, -2.9F, -0.1F, 0, -0.06F}});
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? -1 : 1;
            scatter(this.arms[i], "ribbon", 2, 8, 0, new float[][] {{s * 1.8F, -1, 0, 0, 1.57F, 0}, {0, 2, 2.2F, 0.15F, 0, 0}});
            scatter(this.fores[i], "shred", 2, 7, 0, new float[][] {{0, 1, 2.2F, 0.2F, 0, 0}, {s * 1.7F, 3, 0, 0, 1.57F, 0}});
            // fingers like pen nibs
            scatter(this.hands[i], "nib", 1, 5, 1, new float[][] {{-1.1F, 0.6F, -1, -0.15F, 0, 0.1F}, {0, 0.8F, -1.1F, -0.2F, 0, 0}, {1.1F, 0.6F, -1, -0.15F, 0, -0.1F}, {0.4F, 0.4F, 1.2F, 0.35F, 0, 0}});
        }
    }

    private void hollowKing() {
        part(this.head, "helm", 0.6F, -4, -8, -4, 8, 8, 8);
        part(this.head, "crown", 0.2F, -5, -10, -5, 10, 2, 10);
        // the names he took, standing up like points of a crown
        float[][] tags = new float[10][];
        for (int i = 0; i < tags.length; i++) {
            float a = (float) (Math.PI * 2 * i / tags.length);
            tags[i] = new float[] {(float) -Math.sin(a) * 5, -9.4F, (float) -Math.cos(a) * 5, (float) Math.PI - 0.12F, a, 0};
        }
        for (int i = 0; i < tags.length; i++) {
            float[] p = tags[i];
            // turned to its place first, then upside down so that it stands
            PartDefinition at = this.head.addOrReplaceChild("crown_" + i, CubeListBuilder.create(), at(p[0], p[1], p[2], 0, p[4], 0));
            at.addOrReplaceChild("crown_tag_" + i, add(CubeListBuilder.create(), "tag", -1.5F, i % 2 == 0 ? -6 : -4.6F, -0.5F, 3, 6, 1, -0.2F, false), at(0, 0, 0, 0.14F, 0, 0));
        }
        part(this.torso, "void", 0, -3, -13.6F, -2.5F, 6, 3, 5);
        part(this.torso, "cuirass", 0.5F, -5, -12, -2.5F, 10, 9, 5);
        part(this.torso, "gorget", 0, -5, -13, -3.5F, 10, 2, 7);
        belt();
        robe(7);
        joint(this.torso, "cape_back", at(0, -11.6F, 3.6F), -6.5F, 0, -0.5F, 13, 21, 1);
        for (int i = 0; i < 2; i++) {
            side(this.arms[i], "pauldron", i, at(0, -1, 0, 0, 0, i == 0 ? -0.15F : 0.15F), -4.5F, -3, -3.5F, 7, 5, 7, 0);
            side(this.fores[i], "gauntlet", i, PartPose.ZERO, -3, 0.5F, -2.5F, 6, 4, 5, 0.1F);
            side(this.shins[i], "greave", i, PartPose.ZERO, -2.5F, -1, -2.6F, 5, 5, 5, 0.1F);
        }
        CubeListBuilder b = box("handle", -0.5F, -0.5F, -3, 1, 1, 9, 0.2F);
        add(b, "guard", -1, -4, -4, 2, 8, 1, 0.1F, false);
        add(b, "blade", -0.5F, -2, -26, 1, 4, 22, 0.1F, false);
        weapon(0, b);
    }
}
