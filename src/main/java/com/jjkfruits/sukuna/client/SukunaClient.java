package com.jjkfruits.sukuna.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.sukuna.SukunaRegistry;
import com.jjkfruits.sukuna.arms.ArmsData;
import com.jjkfruits.sukuna.network.SukunaChantPayload;
import com.jjkfruits.sukuna.technique.SukunaTechniques;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only setup for this character (called from JJKClient, client dist only). */
public final class SukunaClient {
    private SukunaClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class,
            e -> e.registerLayerDefinition(SukunaShadowModel.LAYER, SukunaShadowModel::createBodyLayer));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class,
            e -> e.registerEntityRenderer(SukunaRegistry.SUKUNA_SHADOW.get(), SukunaShadowRenderer::new));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, SukunaClient::onAddLayers);
        modBus.addListener(RegisterRenderStateModifiersEvent.class, SukunaClient::onRegisterModifiers);
        modBus.addListener(RegisterClientPayloadHandlersEvent.class,
            e -> e.register(SukunaChantPayload.TYPE, (p, ctx) -> ChantOverlay.receive(p)));
        modBus.addListener(RegisterGuiLayersEvent.class,
            e -> e.registerAbove(VanillaGuiLayers.HOTBAR, JJKFruits.id("sukuna_chant"), ChantOverlay::render));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onClientTick());
    }

    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(type);
            if (renderer != null) {
                renderer.addLayer(new SukunaPlayerLayer(renderer, type == PlayerModelType.SLIM));
            }
        }
    }

    private static void onRegisterModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (!(avatar instanceof Player player)) {
                    state.setRenderData(SukunaRenderData.KEY, null);
                    return;
                }
                CursedData cursed = player.getExistingDataOrNull(com.jjkfruits.registry.ModAttachments.CURSED.get());
                if (cursed == null || !cursed.sukuna) {
                    state.setRenderData(SukunaRenderData.KEY, null);
                    return;
                }
                SukunaRenderData data = new SukunaRenderData();
                data.hybrid = cursed.gojo;
                ArmsData arms = player.getExistingDataOrNull(SukunaRegistry.ARMS.get());
                ItemModelResolver resolver = Minecraft.getInstance().getItemModelResolver();
                for (int i = 0; i < 2; i++) {
                    ItemStack stack = arms == null ? ItemStack.EMPTY : arms.get(i);
                    data.stacks[i] = stack.copy();
                    resolver.updateForLiving(data.items[i], stack,
                        i == ArmsData.RIGHT ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, player);
                }
                state.setRenderData(SukunaRenderData.KEY, data);
            }
        });
    }

    private static void onClientTick() {
        ChantOverlay.tick();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            // Lets the HUD show Domain Amplification as ON (Technique.isToggledOn only sees CursedData).
            SukunaTechniques.AMPLIFIED_VIEW.put(CursedData.get(player), player.getData(SukunaRegistry.AMPLIFIED.get()));
        }
    }
}
