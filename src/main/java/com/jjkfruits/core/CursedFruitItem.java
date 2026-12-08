package com.jjkfruits.core;

import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/**
 * A cursed fruit. Not craftable, not in any creative tab, and tagged c:hidden_from_recipe_viewers so JEI/EMI/REI
 * hide it. Each fruit is unique ({@link FruitRegistry}): only one valid copy can exist, and once someone holds its
 * power no copy can exist at all. Any other copy crumbles to dust as soon as it is in a player's inventory.
 */
public class CursedFruitItem extends Item {
    private static final java.util.Map<Sorcerer, CursedFruitItem> BY_SORCERER = new java.util.EnumMap<>(Sorcerer.class);

    public static @Nullable CursedFruitItem of(Sorcerer sorcerer) {
        return BY_SORCERER.get(sorcerer);
    }

    private final Sorcerer sorcerer;
    private final BiConsumer<ServerPlayer, ItemStack> onEaten;

    public CursedFruitItem(Properties properties, Sorcerer sorcerer, BiConsumer<ServerPlayer, ItemStack> onEaten) {
        super(properties);
        this.sorcerer = sorcerer;
        BY_SORCERER.put(sorcerer, this);
        this.onEaten = onEaten;
    }

    /** Default properties for a fruit item. */
    public static Properties fruitProperties(Properties p) {
        return p.stacksTo(1)
            .fireResistant() // the Sukuna fruit is born in lava
            .rarity(Rarity.EPIC)
            .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).alwaysEdible().build());
    }

    public Sorcerer sorcerer() {
        return this.sorcerer;
    }

    private static final String SERIAL = "jjkfruits_serial";

    public static long serialOf(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLongOr(SERIAL, 0L);
    }

    /**
     * Whether this copy is the one valid fruit of its kind. Only fruits born from a chest thrown into water/lava
     * (or given back by Sukuna's trial) carry the secret token; anything else crumbles. Server side only.
     */
    public boolean validate(ItemStack stack, MinecraftServer server) {
        FruitRegistry reg = FruitRegistry.get(server);
        if (reg.claimed(this.sorcerer)) {
            return false;
        }
        long serial = serialOf(stack);
        if (serial == 0) {
            return false; // not born from a chest (for example /give or the creative menu)
        }
        long current = reg.serial(this.sorcerer);
        if (current == 0) {
            return reg.adopt(this.sorcerer, serial);
        }
        return serial == current;
    }

    /**
     * Bring the one fruit of this kind into the world, if there is none yet and nobody holds its power.
     * Returns null otherwise.
     */
    public static @Nullable ItemStack mint(MinecraftServer server, CursedFruitItem item) {
        FruitRegistry reg = FruitRegistry.get(server);
        if (reg.claimed(item.sorcerer) || reg.serial(item.sorcerer) != 0) {
            return null;
        }
        ItemStack stack = new ItemStack(item);
        long issued = reg.issue(item.sorcerer);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(SERIAL, issued));
        return stack;
    }

    /** A fresh valid fruit (the trial gives it back): no other copy may exist then. */
    public static ItemStack returnFruit(MinecraftServer server, CursedFruitItem item) {
        FruitRegistry reg = FruitRegistry.get(server);
        reg.reserve(item.sorcerer, null);
        ItemStack stack = new ItemStack(item);
        long issued = reg.issue(item.sorcerer);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(SERIAL, issued));
        return stack;
    }

    private static void crumble(ItemStack stack, ServerLevel level, Entity holder) {
        Item item = stack.getItem();
        stack.setCount(0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, item),
            holder.getX(), holder.getY() + 1.0, holder.getZ(), 20, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, holder.getX(), holder.getY(), holder.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
        if (holder instanceof ServerPlayer p) {
            p.sendOverlayMessage(Component.translatable("message.jjkfruits.fruit_crumbles").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof Player && !stack.isEmpty() && !validate(stack, level.getServer())) {
            crumble(stack, level, owner);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server && !CursedData.get(player).has(this.sorcerer)) {
            ItemStack stack = player.getItemInHand(hand);
            if (!validate(stack, server.getServer())) {
                crumble(stack, server, player);
                return InteractionResult.FAIL;
            }
        }
        if (CursedData.get(player).has(this.sorcerer)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.jjkfruits.already_have").withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack eaten = stack.copyWithCount(1);
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (entity instanceof ServerPlayer player && !CursedData.get(player).has(this.sorcerer)) {
            // From now on no copy may exist: the power is being claimed (Sukuna's trial releases it if lost).
            FruitRegistry.get(player.level().getServer()).reserve(this.sorcerer, player.getUUID());
            this.onEaten.accept(player, eaten);
        }
        return result;
    }
}
