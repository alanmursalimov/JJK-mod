package com.jjkfruits.chars.hakari.client;

import com.jjkfruits.chars.hakari.HakariContent;
import com.jjkfruits.chars.hakari.HakariDomainPayload;

import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-side setup for Hakari (pachinko machines, jackpot dance, domain song). Called from JJKClient. */
public final class HakariClient {
    private HakariClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterClientPayloadHandlersEvent.class,
            e -> e.register(HakariDomainPayload.TYPE, (p, ctx) -> HakariDomainFx.receive(p)));
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class,
            e -> e.registerLayerDefinition(BingoMachineModel.LAYER, BingoMachineModel::createLayer));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            e -> e.registerEntityRenderer(HakariContent.BINGO_MACHINE.get(), BingoMachineRenderer::new));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                HakariDance.setRenderData(avatar, state);
            }
        }));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            HakariDomainFx.tick();
            HakariDance.tickCamera();
        });
    }
}
