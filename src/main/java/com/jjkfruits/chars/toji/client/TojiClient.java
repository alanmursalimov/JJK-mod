package com.jjkfruits.chars.toji.client;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.registry.ModAttachments;

import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/** Client-side setup for Toji: the Weapon Worm worn on his body. Called from JJKClient. */
public final class TojiClient {
    private TojiClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.AddLayers.class, TojiClient::onAddLayers);
        modBus.addListener(RegisterRenderStateModifiersEvent.class, TojiClient::onRegisterModifiers);
    }

    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(type);
            if (renderer != null) {
                renderer.addLayer(new TojiWormLayer(renderer));
            }
        }
    }

    private static void onRegisterModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                CursedData cursed = avatar instanceof Player player ? player.getExistingDataOrNull(ModAttachments.CURSED.get()) : null;
                state.setRenderData(TojiRenderData.KEY, cursed != null && cursed.has(Sorcerer.TOJI) ? new TojiRenderData() : null);
            }
        });
    }
}
