package com.jjkfruits.boss.client;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.boss.Duelist;
import com.jjkfruits.boss.Role;
import com.jjkfruits.curse.CurseBase;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** One entity type, everybody of the tales: body and picture are picked per role just before drawing. */
class DuelistRenderer extends MobRenderer<Duelist, DuelistRenderState, DuelistModel> {
    /** Those with a picture KEY_glow.png. */
    static final Set<Role> GLOWING = EnumSet.of(Role.YUNO, Role.HUSK, Role.TALLOW, Role.SILT, Role.MOTH_MOTHER, Role.GLASS, Role.RAILMAN, Role.RIME, Role.SQUALL,
        Role.PAPER_EATER, Role.HOLLOW_KING);

    private final Map<Role, DuelistModel> bodies = new EnumMap<>(Role.class);
    private final Map<Role, Identifier> skins = new EnumMap<>(Role.class);
    private final Map<Role, Identifier> glows = new EnumMap<>(Role.class);
    /** Fighting and talking begin and end softly. */
    private final Map<Duelist, Mood> moods = new WeakHashMap<>();

    private static final class Mood {
        float age;
        float fight;
        float talk;
        float busyUntil;
    }

    DuelistRenderer(EntityRendererProvider.Context context) {
        super(context, new DuelistModel(context.bakeLayer(layer(Role.HARU)), Role.HARU), 0.45F);
        this.bodies.put(Role.HARU, this.model);
        for (Role role : Role.values()) {
            this.bodies.computeIfAbsent(role, r -> new DuelistModel(context.bakeLayer(layer(r)), r));
            this.skins.put(role, JJKFruits.id("textures/entity/role/" + role.key() + ".png"));
            this.glows.put(role, JJKFruits.id("textures/entity/role/" + role.key() + "_glow.png"));
        }
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light, DuelistRenderState state, float yRot, float xRot) {
                if (GLOWING.contains(state.role) && !state.isInvisible) {
                    float a = Mth.clamp(DuelistModel.glow(state), 0.0F, 1.0F);
                    collector.order(1).submitModel(this.getParentModel(), state, pose, RenderTypes.eyes(DuelistRenderer.this.glows.get(state.role)), light,
                        OverlayTexture.NO_OVERLAY, ARGB.white(a), null, state.outlineColor, null);
                }
            }
        });
    }

    static ModelLayerLocation layer(Role role) {
        return new ModelLayerLocation(JJKFruits.id("duelist"), role.key());
    }

    /** Width and height; 1 is the size of a player. */
    static float[] build(Role role) {
        return switch (role) {
            case HARU, BENI, NAGI -> new float[] {0.93F, 0.94F};
            case TETSU -> new float[] {1.12F, 1.12F};
            case ROKU, SABLE -> new float[] {0.98F, 1.0F};
            case SORA -> new float[] {0.92F, 1.07F};
            case YUNO -> new float[] {0.72F, 0.68F};
            case TALLOW -> new float[] {1.02F, 0.98F};
            case SILT, MARROW -> new float[] {1.02F, 1.04F};
            case GLASS, MOTH_MOTHER -> new float[] {0.95F, 1.05F};
            case RAILMAN, HUSK -> new float[] {1.0F, 1.05F};
            case PAPER_EATER -> new float[] {1.04F, 1.12F};
            case HOLLOW_KING -> new float[] {1.12F, 1.14F};
            default -> new float[] {0.96F, 0.98F};
        };
    }

    @Override
    public DuelistRenderState createRenderState() {
        return new DuelistRenderState();
    }

    @Override
    public Identifier getTextureLocation(DuelistRenderState state) {
        return this.skins.get(state.role);
    }

    @Override
    public void extractRenderState(Duelist entity, DuelistRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.role = entity.role();
        state.action = entity.action();
        state.actionTicks = entity.actionTicks(partialTicks);
        state.previous = entity.previousAction();
        state.previousTicks = entity.previousTicks();
        state.seed = entity.getId() % 64 * 1.7F;
        state.phase2 = entity.isPhase2();
        state.hasRedOverlay = entity.hurtTime > 0; // not all through its long death
        Mood mood = this.moods.computeIfAbsent(entity, e -> new Mood());
        float age = state.ageInTicks;
        float passed = Mth.clamp(age - mood.age, 0.0F, 20.0F);
        mood.age = age;
        if (state.action != CurseBase.IDLE) {
            mood.busyUntil = age + 80.0F;
        }
        // a friend stays ready for a while after each of its attacks
        mood.fight = Mth.approach(mood.fight, entity.isFighting() || age < mood.busyUntil ? 1.0F : 0.0F, passed / 10.0F);
        mood.talk = Mth.approach(mood.talk, entity.isTalking() ? 1.0F : 0.0F, passed / 6.0F);
        state.fighting = mood.fight;
        state.talking = mood.talk;
    }

    @Override
    public void submit(DuelistRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = this.bodies.get(state.role);
        super.submit(state, pose, collector, camera);
    }

    @Override
    protected void scale(DuelistRenderState state, PoseStack pose) {
        float[] build = build(state.role);
        pose.scale(build[0] * 0.9375F, build[1] * 0.9375F, build[0] * 0.9375F);
    }

    /** Long arms and weapons reach out of the hit box. */
    @Override
    protected AABB getBoundingBoxForCulling(Duelist entity) {
        return super.getBoundingBoxForCulling(entity).inflate(1.5);
    }

    /** They die in their own way instead of tipping over. */
    @Override
    protected float getFlipDegrees() {
        return 0.0F;
    }

    /** Whoever has never seen them must learn who is who; an enemy's name is on its bar. */
    @Override
    protected boolean shouldShowName(Duelist entity, double distanceToCameraSq) {
        return !entity.isFighting() && distanceToCameraSq < 12.0 * 12.0;
    }

    @Override
    protected Component getNameTag(Duelist entity) {
        return entity.getDisplayName().copy().withColor(entity.role().color);
    }
}
