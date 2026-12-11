package com.michaelsebero.mcpatcher.random;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;

/**
 * Mixed into every {@link net.minecraft.entity.Entity}: where the entity was first seen on the
 * client. Random textures, models and sounds select by spawn biome and height, so an entity keeps
 * its look when it walks into another biome.
 */
public interface SpawnData {

    /** Records the current position and biome, if not done yet. */
    void mcpatcher$captureSpawn();

    @Nullable
    BlockPos mcpatcher$getSpawnPos();

    @Nullable
    Biome mcpatcher$getSpawnBiome();

    /** Last random sound rule/suffix used by this entity (exposed to texture and model rules). */
    int mcpatcher$getSoundSuffix();

    void mcpatcher$setSoundSuffix(int suffix);
}
