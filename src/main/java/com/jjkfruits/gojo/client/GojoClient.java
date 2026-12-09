package com.jjkfruits.gojo.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.gojo.GojoEvents;
import com.jjkfruits.gojo.SixEyesView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only setup for Gojo: Six Eyes sight and glowing eyes. */
public final class GojoClient {
    /** Render data: draw the glowing Six Eyes on this player (Gojo without the blindfold). */
    public static final ContextKey<Boolean> SIX_EYES_GLOW = new ContextKey<>(JJKFruits.id("six_eyes_glow"));
    public static final Identifier EYES_TEXTURE = JJKFruits.id("textures/entity/six_eyes.png");

    private GojoClient() {
    }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                boolean glow = avatar instanceof Player p && CursedData.get(p).hasPowers(com.jjkfruits.core.Sorcerer.GOJO) && !GojoEvents.wearsBlindfold(p) && !p.isInvisible();
                state.setRenderData(SIX_EYES_GLOW, glow ? Boolean.TRUE : null);
            }
        }));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> {
            for (PlayerModelType skin : e.getSkins()) {
                AvatarRenderer<AbstractClientPlayer> renderer = e.getPlayerRenderer(skin);
                if (renderer != null) {
                    renderer.addLayer(new SixEyesLayer(renderer));
                }
            }
        });
    }

    private static void tick() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) {
            SixEyesView.active = false;
            return;
        }
        SixEyesView.viewer = p.getUUID();
        SixEyesView.viewerPos = p.position();
        SixEyesView.active = GojoEvents.sixEyesActive(p);
    }
}
