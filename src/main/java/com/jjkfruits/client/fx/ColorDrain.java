package com.jjkfruits.client.fx;

import java.util.OptionalInt;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.gojo.UnlimitedVoid;
import com.jjkfruits.network.DomainStatePayload.Phase;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Whoever is caught in Unlimited Void sees the colours drain out of the world. Drawn over the finished world and hands,
 * before vanilla's own post effect and the GUI (GameRendererMixin). Not a vanilla post effect itself: there is only one
 * place for those, and their strength cannot change.
 */
public final class ColorDrain {
    private static final float IN_TICKS = 28.0F;
    private static final float OUT_TICKS = 12.0F;

    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
        .withLocation(JJKFruits.id("pipeline/color_drain"))
        .withVertexShader(Identifier.withDefaultNamespace("core/screenquad"))
        .withFragmentShader(JJKFruits.id("post/color_drain"))
        .withSampler("InSampler")
        .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
        .build();

    private static float strength;
    private static float oldStrength;
    /** The picture as it was: a shader cannot read what it draws on. Only there while needed. */
    private static @Nullable RenderTarget copy;

    private ColorDrain() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterRenderPipelinesEvent.class, e -> e.registerPipeline(PIPELINE));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        oldStrength = strength;
        strength = mc.level == null ? 0 : Mth.clamp(strength + (isCaught(mc.player) ? 1 / IN_TICKS : -1 / OUT_TICKS), 0, 1);
        if (copy != null && strength == 0 && oldStrength == 0) {
            copy.destroyBuffers();
            copy = null;
        }
    }

    private static boolean isCaught(@Nullable LocalPlayer player) {
        return player != null && !FxConfig.simpleVisuals() && UnlimitedVoid.isFrozen(player) && DomainVisuals.active().stream()
            .anyMatch(d -> d.visual().equals(RoomVisual.VOID) && d.phase() != Phase.COLLAPSE && player.position().distanceTo(d.center()) < d.radius());
    }

    /** At the end of GameRenderer.renderLevel. */
    public static void draw() {
        float now = Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), oldStrength, strength);
        if (now <= 0) {
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (copy == null) {
            copy = new TextureTarget("jjkfruits color drain", main.width, main.height, false);
        } else if (copy.width != main.width || copy.height != main.height) {
            copy.resize(main.width, main.height);
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(main.getColorTexture(), copy.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
        GpuBufferSlice values = RenderSystem.getDynamicUniforms()
            .writeTransform(new Matrix4f(), new Vector4f(1, 1, 1, (float) Mth.smoothstep(now)), new Vector3f(), new Matrix4f());
        try (RenderPass pass = encoder.createRenderPass(() -> "Color drain", main.getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("DynamicTransforms", values);
            pass.bindTexture("InSampler", copy.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(0, 3);
        }
    }
}
