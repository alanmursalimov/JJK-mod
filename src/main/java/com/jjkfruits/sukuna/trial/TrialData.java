package com.jjkfruits.sukuna.trial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Saved state of a running mindscape trial: where to send the player back to. */
public record TrialData(boolean active, ResourceKey<Level> returnLevel, Vec3 returnPos, float yRot, float xRot) {
    public static final TrialData NONE = new TrialData(false, Level.OVERWORLD, Vec3.ZERO, 0.0F, 0.0F);

    public static final Codec<TrialData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("active", false).forGetter(TrialData::active),
        Level.RESOURCE_KEY_CODEC.optionalFieldOf("level", Level.OVERWORLD).forGetter(TrialData::returnLevel),
        Vec3.CODEC.optionalFieldOf("pos", Vec3.ZERO).forGetter(TrialData::returnPos),
        Codec.FLOAT.optionalFieldOf("yRot", 0.0F).forGetter(TrialData::yRot),
        Codec.FLOAT.optionalFieldOf("xRot", 0.0F).forGetter(TrialData::xRot)
    ).apply(i, TrialData::new));
}
