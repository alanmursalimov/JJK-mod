package com.jjkfruits.story.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The bodies of the story's people: one skeleton with elbows and knees, then each one's clothes and hair. Texture boxes
 * are packed in the order they are made (128x128, painted at double size), so a new box means new pictures.
 */
final class PersonMesh {
    /** Setsu, Daigo, Mio, Itsuki (the order of Person), then the four civilians. */
    static final String[] NAMES = {"setsu", "daigo", "mio", "itsuki", "civilian_0", "civilian_1", "civilian_2", "civilian_3"};
    static final int SETSU = 0;
    static final int DAIGO = 1;
    static final int MIO = 2;
    static final int ITSUKI = 3;
    static final int OFFICE = 4;
    static final int HOODIE = 5;
    static final int COAT = 6;
    static final int ELDER = 7;

    private static final int SIZE = 128;

    private int u;
    private int v;
    private int shelf;

    private PersonMesh() {
    }

    /** A box of whole units, grown by {@code grow} without taking more picture. */
    private CubeListBuilder box(float x, float y, float z, int w, int h, int d, float grow) {
        int bw = 2 * (w + d);
        int bh = h + d;
        if (this.u + bw > SIZE) {
            this.u = 0;
            this.v += this.shelf;
            this.shelf = 0;
        }
        if (this.v + bh > SIZE) {
            throw new IllegalStateException("Person texture is full");
        }
        CubeListBuilder b = CubeListBuilder.create().texOffs(this.u, this.v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
        this.u += bw;
        this.shelf = Math.max(this.shelf, bh);
        return b;
    }

    private PartDefinition part(PartDefinition parent, String name, float x, float y, float z, int w, int h, int d) {
        return parent.addOrReplaceChild(name, box(x, y, z, w, h, d, 0), PartPose.ZERO);
    }

    private PartDefinition part(PartDefinition parent, String name, float grow, float x, float y, float z, int w, int h, int d) {
        return parent.addOrReplaceChild(name, box(x, y, z, w, h, d, grow), PartPose.ZERO);
    }

    private PartDefinition joint(PartDefinition parent, String name, PartPose pose, float x, float y, float z, int w, int h, int d) {
        return parent.addOrReplaceChild(name, box(x, y, z, w, h, d, 0), pose);
    }

    private static PartPose at(float x, float y, float z) {
        return PartPose.offset(x, y, z);
    }

    private static PartPose at(float x, float y, float z, float xRot, float yRot, float zRot) {
        return PartPose.offsetAndRotation(x, y, z, xRot, yRot, zRot);
    }

    static LayerDefinition create(int who) {
        PersonMesh m = new PersonMesh();
        MeshDefinition mesh = new MeshDefinition();
        int w = who == DAIGO ? 10 : who == ITSUKI ? 7 : 8;
        int d = who == DAIGO ? 5 : 4;
        int arm = who == SETSU || who == MIO || who == ITSUKI || who == COAT ? 3 : 4;

        PartDefinition hips = mesh.getRoot().addOrReplaceChild("hips", CubeListBuilder.create(), at(0, 12, 0));
        PartDefinition torso = m.part(hips, "torso", -w / 2.0F, -12, -d / 2.0F, w, 12, d);
        PartDefinition head = m.joint(torso, "head", at(0, -12, 0), -4, -8, -4, 8, 8, 8);
        m.part(head, "nose", -0.5F, -3.6F, -4.7F, 1, 2, 1);
        float shoulder = w / 2.0F + arm / 2.0F;
        PartDefinition rightArm = m.joint(torso, "right_arm", at(-shoulder, -10, 0), -arm / 2.0F, -2, -2, arm, 6, 4);
        PartDefinition leftArm = m.joint(torso, "left_arm", at(shoulder, -10, 0), -arm / 2.0F, -2, -2, arm, 6, 4);
        int reach = who == DAIGO ? 7 : 6; // long enough for folded arms to cross
        PartDefinition rightFore = rightArm.addOrReplaceChild("right_fore", m.box(-arm / 2.0F, 0, -2, arm, reach, 4, -0.05F), at(0, 4, 0));
        PartDefinition leftFore = leftArm.addOrReplaceChild("left_fore", m.box(-arm / 2.0F, 0, -2, arm, reach, 4, -0.05F), at(0, 4, 0));
        PartDefinition[] shins = new PartDefinition[2];
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "right" : "left";
            PartDefinition leg = m.joint(hips, side + "_leg", at(i == 0 ? -w / 4.0F : w / 4.0F, 0, 0), -2, 0, -2, 4, 6, 4);
            shins[i] = leg.addOrReplaceChild(side + "_shin", m.box(-2, 0, -2, 4, 6, 4, -0.05F), at(0, 6, 0));
            // the shoe turns at the sole so it can stay flat in a crouch
            shins[i].addOrReplaceChild(side + "_shoe", m.box(-2, -2, -3, 4, 2, 5, 0.12F), at(0, 6, 0));
        }

        switch (who) {
            case SETSU -> m.setsu(hips, torso, head, rightFore, leftFore);
            case DAIGO -> m.daigo(hips, torso, head, rightFore, shins);
            case MIO -> m.mio(hips, torso, head, leftFore, shins);
            case ITSUKI -> m.itsuki(hips, torso, head, rightFore, leftFore);
            case OFFICE -> m.office(torso, head, leftFore);
            case HOODIE -> m.hoodie(torso, head);
            case COAT -> m.coat(hips, torso, head);
            default -> m.elder(torso, head);
        }
        return LayerDefinition.create(mesh, SIZE, SIZE);
    }

    private PartDefinition hair(PartDefinition head, float grow) {
        return part(head, "hair", grow, -4, -8, -4, 8, 8, 8);
    }

    private void setsu(PartDefinition hips, PartDefinition torso, PartDefinition head, PartDefinition rightFore, PartDefinition leftFore) {
        hair(head, 0.45F);
        part(head, "bun", -2.5F, -9, 2.5F, 5, 4, 4);
        part(head, "knot", -1.5F, -10.8F, 3, 3, 2, 3);
        PartDefinition pin = joint(head, "pin", at(0, -8, 5.2F, 0, 0, 0.36F), -4.5F, -0.5F, -0.5F, 9, 1, 1);
        part(pin, "bead", -0.2F, -5.8F, -1, -1, 2, 2, 2);
        joint(pin, "tassel", at(-5, 0.8F, 0), -0.5F, 0, -0.5F, 1, 3, 1);
        part(head, "lock_left", 3.5F, -5, -4.8F, 1, 7, 1);
        part(head, "lock_right", -4.5F, -5, -4.8F, 1, 5, 1);
        part(torso, "collar", 0.1F, -4.5F, -13, -2.5F, 9, 2, 5);
        part(torso, "obi", 0.1F, -4, -3, -2, 8, 3, 4);
        joint(torso, "stole", at(2.2F, -12, -2.7F), -1.5F, 0, -0.5F, 3, 15, 1);
        joint(torso, "stole_short", at(-2.2F, -12, -2.55F), -1, 0, -0.5F, 2, 7, 1);
        PartDefinition skirt = part(hips, "skirt", -4.5F, -0.6F, -3, 9, 7, 6);
        joint(skirt, "skirt_hem", at(0, 6, 0), -5, 0, -3.5F, 10, 6, 7);
        for (PartDefinition fore : new PartDefinition[] {rightFore, leftFore}) {
            // deep sleeves: they hang from the underside of a raised forearm
            part(fore, fore == rightFore ? "right_sleeve" : "left_sleeve", -2.5F, 0.8F, -2.5F, 5, 6, 7);
        }
    }

    private void daigo(PartDefinition hips, PartDefinition torso, PartDefinition head, PartDefinition rightFore, PartDefinition[] shins) {
        hair(head, 0.3F);
        part(head, "beard", -3, -1.4F, -4.7F, 6, 2, 1);
        part(torso, "jacket", 0.4F, -5, -12, -2.5F, 10, 12, 5);
        joint(torso, "collar_right", at(-3.5F, -12, -1.5F, 0.1F, 0, -0.35F), -1.5F, -1.6F, -1.5F, 3, 2, 4);
        joint(torso, "collar_left", at(3.5F, -12, -1.5F, 0.1F, 0, 0.35F), -1.5F, -1.6F, -1.5F, 3, 2, 4);
        part(torso, "radio", 1.6F, -10, -3.7F, 3, 4, 1);
        part(torso, "antenna", 3.2F, -13, -3.4F, 1, 3, 1);
        part(torso, "belt", -5.5F, -2.2F, -3, 11, 2, 6);
        joint(torso, "torch", at(-5.2F, -0.5F, -2.6F, 0, 0, 0.12F), -1, 0, -1, 2, 5, 2);
        joint(hips, "tail_right", at(-2.6F, 0, 2.6F), -2.7F, 0, -0.5F, 5, 10, 1);
        joint(hips, "tail_left", at(2.6F, 0, 2.6F), -2.3F, 0, -0.5F, 5, 11, 1);
        joint(hips, "front_right", at(-3.8F, 0, -2.8F), -1.7F, 0, -0.5F, 3, 8, 1);
        joint(hips, "front_left", at(3.8F, 0, -2.8F), -1.3F, 0, -0.5F, 3, 8, 1);
        joint(hips, "side_right", at(-5.3F, 0, 0), -0.5F, 0, -2.5F, 1, 9, 5);
        joint(hips, "side_left", at(5.3F, 0, 0), -0.5F, 0, -2.5F, 1, 9, 5);
        part(rightFore, "roll", -2.5F, -0.6F, -2.5F, 5, 2, 5);
        part(shins[0], "right_boot", -2.5F, 2.4F, -2.5F, 5, 2, 5);
        part(shins[1], "left_boot", -2.5F, 2.4F, -2.5F, 5, 2, 5);
    }

    private void mio(PartDefinition hips, PartDefinition torso, PartDefinition head, PartDefinition leftFore, PartDefinition[] shins) {
        hair(head, 0.5F);
        part(head, "fringe", -4.5F, -8.8F, -5, 9, 3, 1);
        joint(head, "back_tuft", at(0.3F, -3, 4.2F, 0.55F, 0, -0.08F), -3.5F, 0, -1, 7, 4, 2);
        joint(head, "tuft_right", at(-4.7F, -4.5F, -1.2F, 0, 0, 0.18F), -0.5F, 0, -1.5F, 1, 7, 3);
        joint(head, "tuft_left", at(4.7F, -4.5F, -1, 0, 0, -0.22F), -0.5F, 0, -1.5F, 1, 5, 3);
        joint(head, "cowlick", at(0.4F, -8.4F, -1, 0, -0.4F, 1.3F), -0.5F, -3, -0.5F, 1, 3, 1);
        part(torso, "jacket", 0.35F, -4, -12, -2, 8, 8, 4);
        part(torso, "collar", 0.1F, -4.5F, -13.6F, -2.5F, 9, 3, 5);
        part(torso, "sash", 0.1F, -4, -2.4F, -2, 8, 2, 4);
        joint(torso, "sash_tail", at(2.8F, -1, -2.8F, 0, 0, -0.1F), -1, 0, -0.5F, 2, 9, 1);
        part(hips, "shorts", 0.3F, -4, -0.5F, -2, 8, 4, 4);
        PartDefinition book = leftFore.addOrReplaceChild("book", CubeListBuilder.create(), at(-1.2F, 6, -3));
        joint(book, "page_left", at(0, 0, 0), 0, -2, -0.5F, 3, 4, 1);
        joint(book, "page_right", at(0, 0, 0), -3, -2, -0.5F, 3, 4, 1);
        part(shins[0], "right_cuff", -2.5F, 2.6F, -2.5F, 5, 2, 5);
        part(shins[1], "left_cuff", -2.5F, 2.6F, -2.5F, 5, 2, 5);
    }

    private void itsuki(PartDefinition hips, PartDefinition torso, PartDefinition head, PartDefinition rightFore, PartDefinition leftFore) {
        hair(head, 0.35F);
        part(head, "fringe", -4.6F, -8.6F, -4.9F, 6, 3, 1);
        PartDefinition tail = joint(head, "ponytail", at(0, -3, 4.6F, 0.22F, 0, 0.06F), -1, 0, -1, 2, 9, 2);
        part(tail, "tie", 0.1F, -1.5F, 0.5F, -1.5F, 3, 1, 3);
        part(head, "glasses", -4.5F, -5, -4.95F, 9, 3, 0);
        part(head, "temple_right", -4.55F, -4.6F, -4.9F, 0, 1, 5);
        part(head, "temple_left", 4.55F, -4.6F, -4.9F, 0, 1, 5);
        part(torso, "coat", 0.35F, -3.5F, -12, -2, 7, 12, 4);
        part(torso, "collar", 0.15F, -4, -14, -2, 8, 3, 4);
        PartDefinition tube = joint(torso, "tube", at(0.4F, -6.5F, 3.4F, 0, 0, 0.72F), -1, -7, -1, 2, 14, 2);
        part(tube, "tube_cap", -1.5F, -8.6F, -1.5F, 3, 2, 3);
        part(tube, "tube_end", -1.5F, 6.2F, -1.5F, 3, 1, 3);
        joint(hips, "tail_right", at(-2, 0, 2.4F), -2.2F, 0, -0.5F, 4, 12, 1);
        joint(hips, "tail_left", at(2, 0, 2.4F), -1.8F, 0, -0.5F, 4, 13, 1);
        joint(hips, "front_right", at(-2.7F, 0, -2.4F), -1.5F, 0, -0.5F, 3, 11, 1);
        joint(hips, "front_left", at(2.7F, 0, -2.4F), -1.5F, 0, -0.5F, 3, 11, 1);
        joint(hips, "side_right", at(-3.8F, 0, 0), -0.5F, 0, -2, 1, 11, 4);
        joint(hips, "side_left", at(3.8F, 0, 0), -0.5F, 0, -2, 1, 11, 4);
        PartDefinition scroll = joint(hips, "scroll_1", at(-4.9F, -0.5F, -1, 0, 0, 0.14F), -1, 0, -1, 2, 6, 2);
        part(scroll, "scroll_1_cap", 0.1F, -1.5F, -1, -1.5F, 3, 1, 3);
        PartDefinition second = joint(hips, "scroll_2", at(-4.7F, 0, 1.4F, -0.15F, 0, 0.06F), -1, 0, -1, 2, 5, 2);
        part(second, "scroll_2_cap", 0.1F, -1.5F, -1, -1.5F, 3, 1, 3);
        joint(hips, "case", at(4.9F, -0.8F, 0, 0, 0, -0.1F), -1, 0, -2, 2, 5, 4);
        part(rightFore, "brush", -0.5F, 4.6F, -4, 1, 1, 7);
        part(leftFore, "pad", -4, 2, -3.2F, 6, 7, 1);
    }

    private void office(PartDefinition torso, PartDefinition head, PartDefinition leftFore) {
        hair(head, 0.3F);
        part(torso, "jacket", 0.3F, -4, -12, -2, 8, 12, 4);
        joint(torso, "tie", at(0.3F, -10.8F, -2.6F, -0.04F, 0, -0.09F), -0.5F, 0, -0.5F, 1, 8, 1);
        part(leftFore, "bag", -1, 5.5F, -3.5F, 2, 5, 7);
    }

    private void hoodie(PartDefinition torso, PartDefinition head) {
        hair(head, 0.45F);
        joint(torso, "hood", at(0, -12.4F, 2.4F, -0.25F, 0, 0), -4, 0, -1, 8, 5, 3);
        part(torso, "jacket", 0.45F, -4, -12, -2, 8, 12, 4);
        part(torso, "phones", -4.5F, -13.4F, -3, 9, 2, 6);
        joint(torso, "string_right", at(-1.6F, -11.4F, -2.8F), -0.5F, 0, -0.5F, 1, 4, 1);
        joint(torso, "string_left", at(1.4F, -11.4F, -2.8F), -0.5F, 0, -0.5F, 1, 5, 1);
    }

    private void coat(PartDefinition hips, PartDefinition torso, PartDefinition head) {
        hair(head, 0.45F);
        joint(head, "hair_back", at(0.2F, -5.5F, 3.8F, 0.08F, 0, 0), -4.5F, 0, -1, 9, 11, 2);
        part(torso, "scarf", -4.5F, -13.4F, -3, 9, 3, 6);
        joint(torso, "scarf_tail", at(-2.2F, -11, -3.1F, -0.05F, 0, 0.08F), -1.5F, 0, -0.5F, 3, 9, 1);
        part(torso, "jacket", 0.3F, -4, -12, -2, 8, 12, 4);
        part(hips, "skirt", -4.5F, -0.6F, -2.5F, 9, 8, 5);
        joint(hips, "handbag", at(5, -1.5F, 0.5F, 0, 0, -0.08F), -1, 0, -2.5F, 2, 5, 5);
    }

    private void elder(PartDefinition torso, PartDefinition head) {
        hair(head, 0.25F);
        part(head, "cap", -4.5F, -9.6F, -4.5F, 9, 3, 9);
        part(head, "brim", -3.5F, -7.4F, -6.4F, 7, 1, 2);
        part(torso, "vest", 0.7F, -4, -11.5F, -2, 8, 10, 4);
        joint(torso, "towel", at(2.6F, -12.4F, -3, 0, 0, -0.06F), -1, 0, -0.5F, 2, 7, 1);
    }
}
