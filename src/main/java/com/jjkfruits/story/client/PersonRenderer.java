package com.jjkfruits.story.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.story.Person;
import com.jjkfruits.story.StoryPerson;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** One entity type, eight bodies: the model and picture are picked per person just before drawing. */
class PersonRenderer extends MobRenderer<StoryPerson, PersonRenderState, PersonModel> {
    /** Width and height of each body, in the order of {@link PersonMesh#NAMES}. */
    private static final float[][] BUILD = {
        {0.9F, 0.9F}, {1.03F, 1.02F}, {0.9F, 0.91F}, {0.9F, 1.07F},
        {0.93F, 0.95F}, {0.92F, 0.91F}, {0.89F, 0.92F}, {0.96F, 0.9F}};

    private final PersonModel[] bodies;
    private final Identifier[] textures;

    PersonRenderer(EntityRendererProvider.Context context, PersonModel[] bodies) {
        super(context, bodies[0], 0.45F);
        this.bodies = bodies;
        this.textures = new Identifier[bodies.length];
        for (int i = 0; i < bodies.length; i++) {
            this.textures[i] = JJKFruits.id("textures/entity/people/" + PersonMesh.NAMES[i] + ".png");
        }
    }

    /** Height of the middle of the head above the feet, for portraits. */
    static float headHeight(int variant) {
        return 1.75F * BUILD[variant][1] * 0.9375F;
    }

    @Override
    public PersonRenderState createRenderState() {
        return new PersonRenderState();
    }

    @Override
    public Identifier getTextureLocation(PersonRenderState state) {
        return this.textures[state.variant];
    }

    @Override
    public void extractRenderState(StoryPerson entity, PersonRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        Person who = entity.who();
        state.variant = who == Person.CIVILIAN ? Person.CIVILIAN.ordinal() + entity.look() : who.ordinal();
        state.seed = entity.getId() % 64 * 1.3F;
        state.calm = who == Person.CIVILIAN ? entity.calm(partialTicks) : 1.0F;
        state.notice = entity.notice(partialTicks);
        state.talking = 0.0F;
        state.portrait = false;
    }

    @Override
    public void submit(PersonRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = this.bodies[state.variant];
        super.submit(state, pose, collector, camera);
    }

    @Override
    protected void scale(PersonRenderState state, PoseStack pose) {
        // 0.9375 is the player's own size
        float[] build = BUILD[state.variant];
        pose.scale(build[0] * 0.9375F, build[1] * 0.9375F, build[0] * 0.9375F);
    }

    /** Names show when close, in the colour they have in conversations. */
    @Override
    protected boolean shouldShowName(StoryPerson entity, double distanceToCameraSq) {
        return distanceToCameraSq < 8.0 * 8.0;
    }

    @Override
    protected Component getNameTag(StoryPerson entity) {
        return entity.getDisplayName().copy().withColor(entity.who().color);
    }
}
