package com.jjkfruits.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleBiFunction;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.domain.DomainManager;
import com.jjkfruits.domain.HandSign;
import com.jjkfruits.registry.ModAttachments;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Server-side helpers shared by both characters. */
public final class CursedPowers {
    /** Called whenever a player's powers must be (re)applied: login, respawn, dimension change, grant, revoke. */
    public interface RefreshHook {
        void refresh(ServerPlayer player, CursedData data);
    }

    private static final List<RefreshHook> REFRESH_HOOKS = new ArrayList<>();
    /** Multipliers on technique cost: (player, technique) -> factor. All factors are multiplied. */
    private static final List<ToDoubleBiFunction<ServerPlayer, Technique>> COST_MODIFIERS = new ArrayList<>();

    public static final ResourceKey<DamageType> CURSED_TECHNIQUE = damageKey("cursed_technique");
    public static final ResourceKey<DamageType> HOLLOW_PURPLE = damageKey("hollow_purple");
    public static final ResourceKey<DamageType> DOMAIN = damageKey("domain");
    public static final ResourceKey<DamageType> SLASH = damageKey("slash");
    public static final ResourceKey<DamageType> FLAME = damageKey("flame");
    /** Sukuna's World Cutting Slash: cuts space itself, so it ignores Infinity. */
    public static final ResourceKey<DamageType> WORLD_SLASH = damageKey("world_slash");
    /** Damage types in this tag pass through Gojo's Infinity. */
    public static final net.minecraft.tags.TagKey<DamageType> BYPASSES_INFINITY =
        net.minecraft.tags.TagKey.create(Registries.DAMAGE_TYPE, JJKFruits.id("bypasses_infinity"));

    /** Cooldown key: technique burnout after a domain closes (only Reverse Cursed Technique works). */
    public static final String BURNOUT = "burnout";
    /** Cooldown key: cursed energy is stuck at 0 and does not regenerate (after the 200% Hollow Purple). */
    public static final String EXHAUSTED = "exhausted";

    private CursedPowers() {
    }

    private static ResourceKey<DamageType> damageKey(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, JJKFruits.id(name));
    }

    public static void addRefreshHook(RefreshHook hook) {
        REFRESH_HOOKS.add(hook);
    }

    /** Returns a message to block the use (e.g. Higuruma's confiscation), or null to allow it. */
    public interface UseBlocker {
        @org.jspecify.annotations.Nullable Component blocked(ServerPlayer player, Technique technique);
    }

    private static final List<UseBlocker> USE_BLOCKERS = new ArrayList<>();

    /** Add a check that can forbid a technique use (sealed techniques, confiscation ...). */
    public static void addUseBlocker(UseBlocker blocker) {
        USE_BLOCKERS.add(blocker);
    }

    public static void addCostModifier(ToDoubleBiFunction<ServerPlayer, Technique> modifier) {
        COST_MODIFIERS.add(modifier);
    }

    public static void refresh(ServerPlayer player) {
        CursedData data = CursedData.get(player);
        for (RefreshHook hook : REFRESH_HOOKS) {
            hook.refresh(player, data);
        }
    }

    /** Why a player can't earn this power now, or null when they can. */
    public static @org.jspecify.annotations.Nullable Component whyNot(ServerPlayer player, Sorcerer s) {
        CursedData data = CursedData.get(player);
        if (data.has(s)) {
            return Component.translatable("message.jjkfruits.power_already");
        }
        if (JJKConfig.EXCLUSIVE_POWERS.get() && FruitRegistry.get(player.level().getServer()).takenByOther(s, player.getUUID())) {
            return Component.translatable("message.jjkfruits.power_taken", powerName(s));
        }
        int running = s != Sorcerer.SUKUNA && com.jjkfruits.sukuna.trial.SukunaTrial.inTrial(player) ? 1 : 0;
        if (data.owned().size() + running >= JJKConfig.MAX_POWERS.get()) {
            return Component.translatable("message.jjkfruits.power_limit", JJKConfig.MAX_POWERS.get());
        }
        return null;
    }

    public static Component powerName(Sorcerer s) {
        return Component.translatable("ring.jjkfruits.name." + s.key()).withColor(s.color);
    }

    /**
     * A quest reward: gives the power at this mastery, or raises the mastery of a power already held. Respects the
     * one-holder rule and the power limit. Returns false (and changes nothing) when a new power is not allowed.
     */
    public static boolean earn(ServerPlayer player, Sorcerer s, int tier) {
        CursedData data = CursedData.get(player);
        if (!data.has(s)) {
            if (whyNot(player, s) != null) {
                return false;
            }
            data.tiers.put(s, tier);
            grant(player, s);
            return true;
        }
        if (data.tier(s) < tier) {
            data.tiers.put(s, tier);
            sync(player);
            refresh(player);
        }
        return true;
    }

    /** Give a power without any check (commands, Sukuna's trial). Fully mastered unless {@link #earn} set a tier. */
    public static void grant(ServerPlayer player, Sorcerer sorcerer) {
        CursedData data = CursedData.get(player);
        if (sorcerer == Sorcerer.GOJO) {
            data.gojo = true;
        } else if (sorcerer == Sorcerer.SUKUNA) {
            data.sukuna = true;
        } else if (sorcerer != Sorcerer.SHARED) {
            data.fruits.add(sorcerer);
            data.markDirty();
        }
        if (sorcerer != Sorcerer.SHARED) {
            FruitRegistry reg = FruitRegistry.get(player.level().getServer());
            java.util.UUID before = reg.owner(sorcerer);
            if (JJKConfig.EXCLUSIVE_POWERS.get() && before != null && !before.equals(player.getUUID())) {
                ServerPlayer holder = player.level().getServer().getPlayerList().getPlayer(before);
                if (holder != null) {
                    RemovePowersCommand.removePower(holder, sorcerer); // an offline holder loses it at login (reconcile)
                }
            }
            reg.setOwner(sorcerer, player.getUUID());
        }
        data.energy = data.maxEnergy();
        sync(player);
        refresh(player);
    }

    public static void revoke(ServerPlayer player, Sorcerer sorcerer) {
        CursedData data = CursedData.get(player);
        if (sorcerer == Sorcerer.GOJO || sorcerer == Sorcerer.SHARED) {
            data.gojo = false;
            data.infinity = false;
            // floating stays set: the refresh hook below needs it to take the flight ability away
        }
        if (sorcerer == Sorcerer.SUKUNA || sorcerer == Sorcerer.SHARED) {
            data.sukuna = false;
        }
        if (sorcerer == Sorcerer.SHARED) {
            data.fruits.clear();
            data.tiers.clear();
        } else {
            data.fruits.remove(sorcerer);
            data.tiers.remove(sorcerer);
        }
        if (data.startPath == StartPath.UNCHOSEN) {
            data.startPath = StartPath.SORCERER; // losing an old power must not reopen the start screen
        }
        data.markDirty();
        data.energy = Math.min(data.energy, data.maxEnergy());
        sync(player);
        refresh(player);
    }

    public static void sync(ServerPlayer player) {
        CursedData.get(player).consumeDirty();
        player.syncData(ModAttachments.CURSED.get());
    }

    public static float costFor(ServerPlayer player, Technique technique, CursedData data) {
        double factor = 1.0;
        for (ToDoubleBiFunction<ServerPlayer, Technique> m : COST_MODIFIERS) {
            factor *= m.applyAsDouble(player, technique);
        }
        return (float) (technique.cost(player, data) * factor);
    }

    /** Full server-side use flow: ownership, paralysis, cooldown, energy, hand sign for a domain, then activate. */
    public static void tryUse(ServerPlayer player, Technique technique) {
        if (!HandSign.isForming(player)) { // the hands are busy
            use(player, technique, false);
        }
    }

    /** The hand sign is complete: the domain opens now if everything still allows it. */
    public static void finishSign(ServerPlayer player, Technique domain) {
        use(player, domain, true);
    }

    private static void use(ServerPlayer player, Technique technique, boolean signed) {
        CursedData data = CursedData.get(player);
        if (data.path() == StartPath.UNCHOSEN || !Techniques.canUse(data, technique) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        if (technique.isDomain() && releaseOwnDomain(player, data, technique)) {
            return;
        }
        if (DomainManager.isParalyzed(player)) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.paralyzed").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            return;
        }
        for (UseBlocker b : USE_BLOCKERS) {
            Component why = b.blocked(player, technique);
            if (why != null) {
                player.sendOverlayMessage(why);
                return;
            }
        }
        long now = player.level().getGameTime();
        if (data.onCooldown(BURNOUT, now) && !technique.id.equals("reverse_cursed_technique") && !technique.isToggledOn(data)) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.burnout").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
            return;
        }
        boolean switchingOff = technique.isToggle() && technique.isToggledOn(data);
        if (!switchingOff && data.onCooldown(technique.id, now)) {
            long left = (data.cooldownEnd(technique.id) - now + 19) / 20;
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.cooldown", technique.name(), left).withStyle(technique.owner.chat));
            return;
        }
        float cost = switchingOff ? 0.0F : costFor(player, technique, data);
        if (!player.isCreative() && data.energy < cost) {
            player.sendOverlayMessage(Component.translatable("message.jjkfruits.no_energy").withStyle(net.minecraft.ChatFormatting.GRAY));
            return;
        }
        if (technique.isDomain() && !signed) {
            HandSign.begin(player, technique);
            return;
        }
        if (technique.activate(player, data)) {
            if (!player.isCreative()) {
                data.trySpend(cost);
            }
            if (!switchingOff) {
                data.setCooldown(technique.id, now, technique.cooldown(player, data));
            }
            data.markDirty();
            if (!switchingOff) {
                com.jjkfruits.quest.QuestTrackers.onTechnique(player, technique);
            }
        }
    }

    /** Minimum wait after dismissing a domain before that domain can be cast again (10 s). */
    public static final int DOMAIN_RELEASE_COOLDOWN = 20 * 10;

    /**
     * The domain key on the player's own open domain of that character dismisses it: it crumbles, for free, whatever
     * the cast cooldown says. The cast cooldown afterwards is what is left of it, at least
     * {@link #DOMAIN_RELEASE_COOLDOWN}. Returns true when the key press was used up here (released, or the domain is
     * already crumbling). A domain of another character falls through to a normal cast (a clash by rank, see
     * {@link DomainManager#open}).
     */
    private static boolean releaseOwnDomain(ServerPlayer player, CursedData data, Technique technique) {
        com.jjkfruits.domain.Domain own = DomainManager.domainOf(player);
        if (own == null || own.isClosed()) {
            data.removeVar(DomainManager.OPEN_VAR); // stale (for example after a crash)
            return false;
        }
        if (own.owner != technique.owner) {
            return false;
        }
        if (DomainManager.release(own, true)) {
            long now = player.level().getGameTime();
            if (data.cooldownEnd(technique.id) < now + DOMAIN_RELEASE_COOLDOWN) {
                data.setCooldown(technique.id, now, DOMAIN_RELEASE_COOLDOWN);
            }
            data.markDirty();
        }
        return true;
    }

    // ---- damage helpers -------------------------------------------------------------------------------------

    public static DamageSource damage(ServerLevel level, ResourceKey<DamageType> type, Entity attacker) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), attacker);
    }

    public static DamageSource damage(ServerLevel level, ResourceKey<DamageType> type, Entity direct, Entity attacker) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), direct, attacker);
    }

    // ---- block rules ----------------------------------------------------------------------------------------

    /**
     * Whether a technique may remove this block. Never: air, unbreakable blocks (bedrock, barriers, portals frames),
     * domain blocks or blocks inside an open domain. With {@code protectObsidian}: obsidian and crying obsidian too
     * (Blue). Reinforced deepslate is unbreakable already.
     */
    public static boolean canTechniqueBreak(ServerLevel level, BlockPos pos, BlockState state, boolean protectObsidian) {
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (state.is(Blocks.BEDROCK) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY) || state.is(Blocks.NETHER_PORTAL)) {
            return false;
        }
        if (protectObsidian && (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN))) {
            return false;
        }
        if (DomainManager.isProtected(level, pos)) {
            return false;
        }
        return com.jjkfruits.world.SiteKeeper.isArena(level, pos) || level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING);
    }

    public static boolean isSorcerer(Player player) {
        return CursedData.get(player).isSorcerer();
    }
}
