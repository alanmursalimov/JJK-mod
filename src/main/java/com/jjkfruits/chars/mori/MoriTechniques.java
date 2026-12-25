package com.jjkfruits.chars.mori;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.core.Techniques;
import com.jjkfruits.curse.CurseBase;
import com.jjkfruits.curse.CurseGrade;
import com.jjkfruits.gojo.Aim;
import com.jjkfruits.registry.ModSounds;
import com.jjkfruits.util.FX;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Itsuki Mori: weakened curses are written into scrolls, called out again, or spent as one flood of ink. */
public final class MoriTechniques {
    private static final double SEAL_RANGE = 12.0;
    private static final float SEAL_HEALTH = 0.35F;
    private static final int TIDE_SCROLLS = 3;
    private static final float TIDE_CAP = 60.0F;

    static final Technique RELEASE = new Technique("ink_release", Sorcerer.MORI) {
        @Override
        public float cost(ServerPlayer player, CursedData data) {
            return player.isShiftKeyDown() ? 0 : 150;
        }

        @Override
        public int cooldown(ServerPlayer player, CursedData data) {
            return 20;
        }

        @Override
        public boolean activate(ServerPlayer player, CursedData data) {
            Scrolls scrolls = Scrolls.get(player);
            if (player.isShiftKeyDown()) {
                scrolls.recallAll(player);
                return false; // calling back is free and is no use of the technique
            }
            Scroll next = scrolls.nextToRelease();
            if (scrolls.out() >= Scrolls.MAX_OUT) {
                return refuse(player, "too_many", Scrolls.MAX_OUT);
            }
            return next == null ? refuse(player, "no_scroll") : scrolls.release(player, next) || refuse(player, "unreadable");
        }
    };

    private MoriTechniques() {
    }

    static void init() {
        Techniques.register(new Technique("ink_seal", Sorcerer.MORI) {
            @Override
            public float cost(ServerPlayer player, CursedData data) {
                return 250;
            }

            @Override
            public int cooldown(ServerPlayer player, CursedData data) {
                return 60;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                return seal(player);
            }
        });
        Techniques.register(RELEASE);
        Techniques.register(new Technique("ink_archive", Sorcerer.MORI) {
            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                PacketDistributor.sendToPlayer(player, new OpenArchivePayload());
                return false; // reading is no use of a technique
            }
        });
        Techniques.register(new Technique("ink_bind", Sorcerer.MORI) {
            @Override
            public float cost(ServerPlayer player, CursedData data) {
                return 250;
            }

            @Override
            public int cooldown(ServerPlayer player, CursedData data) {
                return 160;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                return bind(player);
            }
        });
        Techniques.register(new Technique("black_tide", Sorcerer.MORI) {
            @Override
            public float cost(ServerPlayer player, CursedData data) {
                return 900;
            }

            @Override
            public int cooldown(ServerPlayer player, CursedData data) {
                return 900;
            }

            @Override
            public boolean activate(ServerPlayer player, CursedData data) {
                return tide(player);
            }
        });
    }

    private static boolean seal(ServerPlayer player) {
        if (!(Aim.of(player, SEAL_RANGE).entity instanceof CurseBase curse)) {
            return refuse(player, "no_curse");
        }
        String why = whyNotSealed(player, curse);
        if (why != null) {
            return refuse(player, why, curse.getType().getDescription());
        }
        float tooMuch = curse.getHealth() - curse.getMaxHealth() * SEAL_HEALTH;
        if (tooMuch > 0) {
            return refuse(player, "too_healthy", curse.getType().getDescription(), Mth.ceil(tooMuch));
        }
        Vec3 dir = curse.position().subtract(player.position()).horizontal().normalize();
        InkFxPayload.send(player.level(), InkFxPayload.Kind.SEAL, curse, player, curse.position(), dir,
            List.of(BuiltInRegistries.ENTITY_TYPE.getKey(curse.getType())));
        MoriTasks.add(new MoriTasks.Seal(player, curse));
        return true;
    }

    private static @Nullable String whyNotSealed(ServerPlayer player, CurseBase curse) {
        if (curse.isBound()) {
            return "bound";
        }
        if (curse.grade().atLeast(CurseGrade.SPECIAL) || curse.isStaged()) {
            return "refuses";
        }
        if (MoriTasks.isBusy(player) || MoriTasks.isBeingSealed(curse)) {
            return "busy";
        }
        return Scrolls.get(player).list.size() >= Scrolls.MAX ? "full" : null;
    }

    private static boolean bind(ServerPlayer player) {
        Vec3 dir = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 from = player.position().add(dir.scale(0.8));
        List<Vec3> path = InkPath.trace(player.level(), from, dir, MoriTasks.STROKE_LENGTH);
        if (path.size() < 2) {
            return refuse(player, "no_ground");
        }
        InkFxPayload.send(player.level(), InkFxPayload.Kind.STROKE, player, player, from, dir, List.of());
        player.level().playSound(null, player.blockPosition(), SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 2.0F, 0.5F);
        FX.sound(player.level(), from, ModSounds.WHOOSH, 1.0F, 0.7F);
        MoriTasks.add(new MoriTasks.Stroke(player, path));
        return true;
    }

    private static boolean tide(ServerPlayer player) {
        Scrolls scrolls = Scrolls.get(player);
        List<Scroll> stored = scrolls.stored();
        if (stored.size() < TIDE_SCROLLS) {
            return refuse(player, "tide_needs", TIDE_SCROLLS);
        }
        if (MoriTasks.isBusy(player)) {
            return refuse(player, "busy");
        }
        // Weakest first, and no scroll is wasted once the wave is as strong as it can be
        float damage = 10;
        int used = 0;
        while (used < stored.size() && (used < TIDE_SCROLLS || !player.isShiftKeyDown() && damage < TIDE_CAP)) {
            damage += switch (stored.get(used++).grade) {
                case FOUR -> 6;
                case THREE -> 9;
                case TWO -> 13;
                default -> 18;
            };
        }
        List<Scroll> spent = stored.subList(0, used);
        spent.forEach(s -> scrolls.remove(player, s));
        player.sendOverlayMessage(Component.translatable("message.jjkfruits.mori.tide", used).withStyle(ChatFormatting.GRAY));
        MoriTasks.add(new MoriTasks.Tide(player, spent, Math.min(damage, TIDE_CAP)));
        return true;
    }

    private static boolean refuse(ServerPlayer player, String why, Object... args) {
        player.sendOverlayMessage(Component.translatable("message.jjkfruits.mori." + why, args).withStyle(ChatFormatting.GRAY));
        return false;
    }
}
