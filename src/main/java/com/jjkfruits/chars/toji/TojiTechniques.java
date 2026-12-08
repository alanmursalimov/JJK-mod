package com.jjkfruits.chars.toji;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Toji's techniques. Heavenly Restriction: none of them cost cursed energy, his power is his body.
 * Registration order = cycle order.
 */
public final class TojiTechniques {
    private TojiTechniques() {
    }

    public static void init() {
        Techniques.register(new Technique("inverted_spear_of_heaven", Sorcerer.TOJI) {
            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 10;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                return weapon(player, TojiContent.INVERTED_SPEAR.get(), 0xE8E8E8);
            }
        });

        Techniques.register(new Technique("playful_cloud", Sorcerer.TOJI) {
            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 10;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                return weapon(player, TojiContent.PLAYFUL_CLOUD.get(), 0xF2F2F2);
            }
        });

        Techniques.register(new Technique("weapon_worm", Sorcerer.TOJI) {
            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 10;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                TojiContent.WeaponWorm worm = player.getData(TojiContent.WORM.get());
                player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, worm),
                    Component.translatable("container.jjkfruits.weapon_worm")));
                ServerLevel level = (ServerLevel) player.level();
                FX.burst(level, ParticleTypes.SMOKE, player.position().add(0, 1, 0), 12, 0.4, 0.05);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHULKER_BOX_OPEN, SoundSource.PLAYERS, 0.8F, 0.7F);
                return true;
            }
        });

        Techniques.register(new Technique("heavenly_dash", Sorcerer.TOJI) {
            @Override
            public int cooldown(ServerPlayer p, CursedData d) {
                return 20 * 2;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                Vec3 look = player.getLookAngle();
                Vec3 dir = new Vec3(look.x, 0, look.z);
                if (dir.lengthSqr() < 1.0E-4) {
                    dir = new Vec3(0, 0, 1);
                }
                TojiTasks.add(new TojiTasks.DashTask(player, dir.normalize()));
                ServerLevel level = (ServerLevel) player.level();
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 1.0F, 1.6F);
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.toji_dash").withStyle(ChatFormatting.GRAY));
                return true;
            }
        });
    }

    /**
     * Summon a weapon into the main hand (from the Weapon Worm if it is stored there, else a fresh one). Using it again
     * while it is in hand stows it back into the inventory.
     */
    private static boolean weapon(ServerPlayer player, Item item, int color) {
        ServerLevel level = (ServerLevel) player.level();
        ItemStack held = player.getMainHandItem();
        if (held.is(item)) {
            ItemStack stow = held.copyAndClear();
            if (!player.getInventory().add(stow)) {
                player.drop(stow, false);
            }
            FX.burst(level, ParticleTypes.CLOUD, player.position().add(0, 1, 0), 10, 0.4, 0.05);
            return true;
        }
        ItemStack summoned = takeFromWorm(player, item);
        if (summoned.isEmpty()) {
            summoned = new ItemStack(item);
        }
        if (!held.isEmpty()) {
            ItemStack previous = held.copyAndClear();
            if (!player.getInventory().add(previous)) {
                player.drop(previous, false);
            }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, summoned);
        Vec3 c = player.position().add(0, 1, 0);
        FX.burst(level, ParticleTypes.CLOUD, c, 14, 0.5, 0.08);
        FX.ring(level, FX.dust(color, 1.2F), c, 0.9, 16);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    private static ItemStack takeFromWorm(ServerPlayer player, Item item) {
        TojiContent.WeaponWorm worm = player.getData(TojiContent.WORM.get());
        for (int i = 0; i < TojiContent.WeaponWorm.SIZE; i++) {
            if (worm.getItem(i).is(item)) {
                return worm.removeItem(i, 1);
            }
        }
        return ItemStack.EMPTY;
    }
}
