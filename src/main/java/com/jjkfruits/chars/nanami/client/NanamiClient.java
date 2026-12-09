package com.jjkfruits.chars.nanami.client;

import java.util.List;

import com.jjkfruits.chars.nanami.NanamiAim;
import com.jjkfruits.client.JJKClient;
import com.jjkfruits.core.CursedData;
import com.jjkfruits.core.Sorcerer;
import com.jjkfruits.core.Technique;
import com.jjkfruits.util.FX;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client-side setup for Nanami: the aim preview of the selected technique. While Collapse or Machete Slash is selected,
 * its area is outlined with yellow dust (only on your own screen): the 5x5 square on the face you look at (or a ring at
 * the end of its reach), and the slash cone in front of you.
 */
public final class NanamiClient {
    private NanamiClient() {
    }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> onClientTick());
    }

    private static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || player.tickCount % 3 != 0 || mc.screen != null) {
            return;
        }
        CursedData data = CursedData.get(player);
        if (!data.has(Sorcerer.NANAMI)) {
            return;
        }
        Technique selected = JJKClient.selectedTechnique(data);
        if (selected == null || selected.owner != Sorcerer.NANAMI) {
            return;
        }
        ParticleOptions dust = FX.dust(0xFFE040, 0.6F);
        List<Vec3> outline;
        switch (selected.id) {
            case "nanami_collapse" -> outline = NanamiAim.collapseOutline(NanamiAim.collapseAim(player), player.getLookAngle(), 0.4);
            case "nanami_machete_slash" -> outline = NanamiAim.slashOutline(player, NanamiAim.flatLook(player), 0.4);
            default -> {
                return;
            }
        }
        for (Vec3 p : outline) {
            level.addParticle(dust, p.x, p.y, p.z, 0, 0, 0);
        }
    }
}
