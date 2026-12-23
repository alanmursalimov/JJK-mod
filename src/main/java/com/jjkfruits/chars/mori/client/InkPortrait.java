package com.jjkfruits.chars.mori.client;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntBinaryOperator;

import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;

/** Ink paintings of curses, made once per kind from its own model and texture, so that every new curse has one. */
final class InkPortrait {
    static final int SIZE = 96;
    private static final float YAW = 28.0F;
    private static final float PITCH = -10.0F;
    private static final float[] WASH = {0.0F, 0.16F, 0.36F, 0.62F, 0.92F};

    private static final Map<Identifier, Identifier> PAINTED = new HashMap<>();

    private InkPortrait() {
    }

    /** The texture for this entity type, or null if it cannot be painted. */
    static @Nullable Identifier of(Identifier curse) {
        if (!PAINTED.containsKey(curse)) {
            PAINTED.put(curse, null);
            try {
                PAINTED.put(curse, paint(curse));
            } catch (IOException | RuntimeException e) { // a scroll without a picture is still a scroll
                JJKFruits.LOGGER.warn("No ink portrait for {}", curse, e);
            }
        }
        return PAINTED.get(curse);
    }

    private static @Nullable Identifier paint(Identifier curse) throws IOException {
        Minecraft mc = Minecraft.getInstance();
        if (!(BuiltInRegistries.ENTITY_TYPE.getValue(curse).create(mc.level, EntitySpawnReason.LOAD) instanceof LivingEntity entity)
            || !(mc.getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?, ?, ?> renderer)) {
            return null;
        }
        int[] pixels = pixels(renderer, entity);
        DynamicTexture texture = new DynamicTexture(() -> "ink portrait " + curse, SIZE, SIZE, true);
        for (int i = 0; i < pixels.length; i++) {
            texture.getPixels().setPixel(i % SIZE, i / SIZE, pixels[i]);
        }
        texture.upload();
        Identifier id = JJKFruits.id("ink_portrait/" + curse.getNamespace() + "/" + curse.getPath());
        mc.getTextureManager().register(id, texture);
        return id;
    }

    @SuppressWarnings("unchecked")
    private static <S extends LivingEntityRenderState> int[] pixels(LivingEntityRenderer<?, ?, ?> any, LivingEntity entity) throws IOException {
        var renderer = (LivingEntityRenderer<LivingEntity, S, EntityModel<S>>) any;
        S state = renderer.createRenderState(entity, 0.0F);
        renderer.getModel().setupAnim(state);
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(renderer.getTextureLocation(state)); NativeImage image = NativeImage.read(in)) {
            return render(renderer.getModel().root(), image.getWidth(), image.getHeight(), image::getPixel);
        }
    }

    /** @param texture color (ARGB) at x, y */
    static int[] render(ModelPart root, int width, int height, IntBinaryOperator texture) {
        // First pass finds what is really visible, the second fills the picture with it
        float[] fit = {SIZE / 2.0F, SIZE / 2.0F, SIZE / 5.0F};
        float[] light = new float[SIZE * SIZE];
        float[] depth = new float[SIZE * SIZE];
        for (int pass = 0; pass < 2; pass++) {
            Arrays.fill(light, -1);
            Arrays.fill(depth, Float.MAX_VALUE);
            raster(root, fit, light, depth, width, height, texture);
            int x0 = SIZE;
            int x1 = 0;
            int y0 = SIZE;
            int y1 = 0;
            for (int i = 0; i < light.length; i++) {
                if (light[i] >= 0) {
                    x0 = Math.min(x0, i % SIZE);
                    x1 = Math.max(x1, i % SIZE);
                    y0 = Math.min(y0, i / SIZE);
                    y1 = Math.max(y1, i / SIZE);
                }
            }
            if (pass == 0 && x1 >= x0) {
                float zoom = (SIZE - 8.0F) / Math.max(x1 - x0 + 1, y1 - y0 + 1);
                fit = new float[] {SIZE / 2.0F + (fit[0] - (x0 + x1 + 1) / 2.0F) * zoom, SIZE / 2.0F + (fit[1] - (y0 + y1 + 1) / 2.0F) * zoom, fit[2] * zoom};
            }
        }
        return wash(light, depth, fit[2]);
    }

    /** Models look towards -z with y down, as the screen does. */
    private static void raster(ModelPart root, float[] fit, float[] light, float[] depth, int width, int height, IntBinaryOperator texture) {
        PoseStack poseStack = new PoseStack();
        poseStack.translate(fit[0], fit[1], 0);
        poseStack.scale(fit[2], fit[2], fit[2]);
        poseStack.mulPose(Axis.XP.rotationDegrees(-PITCH));
        poseStack.mulPose(Axis.YP.rotationDegrees(YAW));
        poseStack.translate(0, -0.75F, 0);
        Vector3f lamp = new Vector3f(-0.45F, -0.7F, -0.55F).normalize();
        root.visit(poseStack, (pose, path, index, cube) -> {
            for (ModelPart.Polygon p : cube.polygons) {
                Vector3f[] at = new Vector3f[4];
                for (int i = 0; i < 4; i++) {
                    ModelPart.Vertex v = p.vertices()[i];
                    at[i] = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f());
                }
                float shade = 0.45F + 0.55F * Math.max(0, pose.normal().transform(new Vector3f(p.normal())).dot(lamp));
                for (int half = 1; half < 3; half++) {
                    triangle(at, p.vertices(), half, shade, light, depth, width, height, texture);
                }
            }
        });
    }

    private static void triangle(Vector3f[] at, ModelPart.Vertex[] v, int half, float shade, float[] light, float[] depth, int width, int height, IntBinaryOperator texture) {
        Vector3f a = at[0];
        Vector3f b = at[half];
        Vector3f c = at[half + 1];
        float area = (b.y - c.y) * (a.x - c.x) + (c.x - b.x) * (a.y - c.y);
        if (Math.abs(area) < 1.0E-5F) {
            return;
        }
        int x1 = Math.min(SIZE - 1, Mth.ceil(Math.max(a.x, Math.max(b.x, c.x))));
        int y1 = Math.min(SIZE - 1, Mth.ceil(Math.max(a.y, Math.max(b.y, c.y))));
        for (int y = Math.max(0, Mth.floor(Math.min(a.y, Math.min(b.y, c.y)))); y <= y1; y++) {
            for (int x = Math.max(0, Mth.floor(Math.min(a.x, Math.min(b.x, c.x)))); x <= x1; x++) {
                float i = ((b.y - c.y) * (x + 0.5F - c.x) + (c.x - b.x) * (y + 0.5F - c.y)) / area;
                float j = ((c.y - a.y) * (x + 0.5F - c.x) + (a.x - c.x) * (y + 0.5F - c.y)) / area;
                float k = 1 - i - j;
                float z = i * a.z + j * b.z + k * c.z;
                int at1 = y * SIZE + x;
                if (i < 0 || j < 0 || k < 0 || z >= depth[at1]) {
                    continue;
                }
                float s = i * v[0].u() + j * v[half].u() + k * v[half + 1].u();
                float t = i * v[0].v() + j * v[half].v() + k * v[half + 1].v();
                int color = texture.applyAsInt(Math.floorMod((int) (s * width), width), Math.floorMod((int) (t * height), height));
                if (ARGB.alpha(color) > 100) {
                    depth[at1] = z;
                    light[at1] = shade * (0.3F * ARGB.red(color) + 0.59F * ARGB.green(color) + 0.11F * ARGB.blue(color)) / 255.0F;
                }
            }
        }
    }

    /** Few flat tones of thinned ink, bold lines where the shape has an edge, and a ragged brush. */
    private static int[] wash(float[] light, float[] depth, float scale) {
        float low = 1;
        float high = 0;
        for (float l : light) {
            if (l >= 0) {
                low = Math.min(low, l);
                high = Math.max(high, l);
            }
        }
        int[] out = new int[light.length];
        for (int i = 0; i < light.length; i++) {
            int x = i % SIZE;
            int y = i / SIZE;
            boolean inside = light[i] >= 0;
            float edge = 0;
            for (int k = 0; k < 4; k++) {
                int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0);
                int ny = y + (k == 2 ? 1 : k == 3 ? -1 : 0);
                int n = ny * SIZE + nx;
                boolean other = nx >= 0 && ny >= 0 && nx < SIZE && ny < SIZE && light[n] >= 0;
                if (inside != other || inside && depth[n] - depth[i] > scale * 0.12F) {
                    edge = 1;
                }
            }
            float grain = Mth.sin(x * 12.9898F + y * 78.233F) * 43758.547F;
            grain -= Mth.floor(grain);
            float ink = 0;
            if (inside) {
                float dark = 1 - (float) Math.sqrt((light[i] - low) / Math.max(0.01F, high - low));
                ink = WASH[Mth.clamp((int) (dark * WASH.length + (grain - 0.5F) * 0.5F), 0, WASH.length - 1)];
            }
            ink = Math.max(ink, edge * (grain > 0.1F ? 0.95F : 0.4F));
            out[i] = ARGB.color((int) (ink * 255), 0x0D111C);
        }
        return out;
    }
}
