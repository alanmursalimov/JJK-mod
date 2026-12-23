package com.jjkfruits.chars.mori;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.core.CursedFruitItem;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.curse.Bond;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.registry.ModAttachments;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Common-side setup of the Ink Archivist: ring icon, techniques, network, and the rules of bound curses. */
public final class MoriContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKFruits.MOD_ID);

    private MoriContent() {
    }

    public static void init(IEventBus modBus) {
        // Only the icon of the character ring; there never was a fruit of this power
        ITEMS.registerItem("mori_scroll", p -> new CursedFruitItem(p, Sorcerer.MORI) {
            @Override
            public InteractionResult use(Level level, Player player, InteractionHand hand) {
                return InteractionResult.PASS;
            }
        });
        ITEMS.register(modBus);
        MoriTechniques.init();
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            PayloadRegistrar r = e.registrar("1");
            r.playToServer(ArchiveClickPayload.TYPE, ArchiveClickPayload.CODEC, ArchiveClickPayload::handle);
            r.playToClient(OpenArchivePayload.TYPE, OpenArchivePayload.CODEC);
            r.playToClient(InkFxPayload.TYPE, InkFxPayload.CODEC);
        });

        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerTickEvent.Post.class, e -> MoriTasks.tick());
        bus.addListener(ServerStoppedEvent.class, e -> MoriTasks.clear());
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                p.getExistingData(ModAttachments.SCROLLS.get()).ifPresent(s -> s.tick(p));
            }
        });
        bus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, e -> recall(e.getEntity()));
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> recall(e.getEntity()));
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> recall(e.getEntity())); // fires before the player is saved
        bus.addListener(EntityTravelToDimensionEvent.class, e -> {
            if (e.getEntity() instanceof CurseBase c && c.isBound()) {
                e.setCanceled(true); // the other side would get a copy that obeys nobody
            }
        });
        bus.addListener(LivingIncomingDamageEvent.class, e -> {
            if (e.getEntity() instanceof CurseBase c && c.master() instanceof ServerPlayer master
                && e.getSource().getEntity() instanceof LivingEntity by && !Bond.mayHarm(master, by)) {
                e.setCanceled(true);
            }
        });
        // Kills of a bound curse drop loot and experience as if its master had struck
        bus.addListener(LivingDamageEvent.Pre.class, e -> {
            if (e.getSource().getEntity() instanceof CurseBase c && c.master() instanceof ServerPlayer master) {
                e.getEntity().setLastHurtByPlayer(master, 100);
            }
        });
    }

    private static void recall(LivingEntity entity) {
        if (entity instanceof ServerPlayer p) {
            p.getExistingData(ModAttachments.SCROLLS.get()).ifPresent(s -> s.recallAll(p));
        }
    }
}
