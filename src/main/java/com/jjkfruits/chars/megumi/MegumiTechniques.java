package com.jjkfruits.chars.megumi;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.CursedPowers;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.summons.SummonKind;
import com.jjkfruits.summons.Summons;
import com.jjkfruits.summons.entity.Mahoraga;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.SimpleMenuProvider;

/** Megumi Fushiguro's Ten Shadows Technique. Registration order = cycle order. */
public final class MegumiTechniques {
    public static final Technique DIVINE_DOGS = Techniques.register(new ShikigamiTechnique("divine_dogs", SummonKind.DIVINE_DOGS, 150.0F));
    public static final Technique NUE = Techniques.register(new ShikigamiTechnique("nue", SummonKind.NUE, 200.0F));
    public static final Technique TOAD = Techniques.register(new ShikigamiTechnique("toad", SummonKind.TOAD, 150.0F));
    public static final Technique MAX_ELEPHANT = Techniques.register(new ShikigamiTechnique("max_elephant", SummonKind.MAX_ELEPHANT, 250.0F));
    public static final Technique ROUND_DEER = Techniques.register(new ShikigamiTechnique("round_deer", SummonKind.ROUND_DEER, 180.0F));

    /**
     * The strongest shikigami. Untamed: the exorcism ritual (sneak + use), expensive, 10 minute cooldown, Mahoraga
     * attacks everyone. Once defeated it is tamed: then this is a toggle like the other shikigami, with no cooldown.
     * Either way it leaves after {@link Mahoraga#LIFE_TICKS}.
     */
    public static final Technique MAHORAGA = Techniques.register(new Technique("mahoraga_ritual", Sorcerer.MEGUMI) {
        private boolean tamed(CursedData d) {
            return d.getVar(Mahoraga.TAMED_VAR, 0.0) == 1.0;
        }

        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return tamed(d) ? 800.0F : 3000.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return tamed(d) ? 0 : 20 * 60 * 10;
        }

        @Override
        public boolean isToggle() {
            return true;
        }

        @Override
        public boolean isToggledOn(CursedData d) {
            return tamed(d) && ShikigamiTechnique.isOn(d, SummonKind.MAHORAGA);
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            if (tamed(data)) {
                // the world decides, not the toggle: it may just have left by itself
                if (Summons.isActive(player, SummonKind.MAHORAGA)) {
                    Summons.dismiss(player, SummonKind.MAHORAGA);
                    ShikigamiTechnique.setOn(data, SummonKind.MAHORAGA, false);
                    MegumiEvents.handSigns(player);
                    return true;
                }
                if (!Summons.summon(player, SummonKind.MAHORAGA)) {
                    player.sendOverlayMessage(Component.translatable("message.jjkfruits.megumi.summon_failed").withStyle(ChatFormatting.DARK_GRAY));
                    return false;
                }
                ShikigamiTechnique.setOn(data, SummonKind.MAHORAGA, true);
                MegumiEvents.handSigns(player);
                MegumiEvents.puddle(player.level(), player.position(), 120);
                return true;
            }
            if (!player.isShiftKeyDown()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.megumi.sneak_ritual").withStyle(ChatFormatting.DARK_GRAY));
                return false;
            }
            // also when it stands in a part of the world that is not loaded
            if (Summons.isActive(player, SummonKind.MAHORAGA) || data.getVar(Mahoraga.RITUAL_VAR, 0.0) > player.level().getGameTime()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.megumi.ritual_running").withStyle(ChatFormatting.DARK_GRAY));
                return false;
            }
            if (!Summons.summon(player, SummonKind.MAHORAGA)) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.megumi.summon_failed").withStyle(ChatFormatting.DARK_GRAY));
                return false;
            }
            player.sendSystemMessage(Component.translatable("message.jjkfruits.megumi.mahoraga_line").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            MegumiEvents.handSigns(player);
            MegumiEvents.puddle(player.level(), player.position(), 200);
            return true;
        }
    });

    /** Shadow Sink: dive into your shadow for 4 seconds, then jump out. */
    public static final Technique SHADOW_SINK = Techniques.register(new Technique("shadow_sink", Sorcerer.MEGUMI) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 350.0F;
        }

        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20 * 12;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            MegumiEvents.startSink(player);
            return true;
        }
    });

    /** Shadow Storage: the shadow realm keeps your things. Opens your ender chest. */
    public static final Technique SHADOW_STORAGE = Techniques.register(new Technique("shadow_storage", Sorcerer.MEGUMI) {
        @Override
        public int cooldown(ServerPlayer p, CursedData d) {
            return 20;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, player.getEnderChestInventory()),
                Component.translatable("menu.jjkfruits.megumi.shadow_storage")));
            if (player.level() instanceof ServerLevel level) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 1.0F, 0.6F);
            }
            MegumiEvents.handSigns(player);
            return true;
        }
    });

    /** Domain: Chimera Shadow Garden. */
    public static final Technique CHIMERA_SHADOW_GARDEN = Techniques.register(new Technique("chimera_shadow_garden", Sorcerer.MEGUMI) {
        @Override
        public float cost(ServerPlayer p, CursedData d) {
            return 2000.0F;
        }

        @Override
        public boolean isDomain() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            return MegumiDomain.cast(player);
        }
    });

    private MegumiTechniques() {
    }

    /** Ten Shadows shikigami are free inside Megumi's own Chimera Shadow Garden. */
    public static void init() {
        CursedPowers.addCostModifier((player, technique) -> {
            if (technique instanceof ShikigamiTechnique && DomainManager.domainOf(player) instanceof MegumiDomain) {
                return 0.0;
            }
            return 1.0;
        });
    }
}
