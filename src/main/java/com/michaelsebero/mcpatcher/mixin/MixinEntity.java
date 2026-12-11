package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.random.SpawnData;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import javax.annotation.Nullable;

@Mixin(Entity.class)
public abstract class MixinEntity implements SpawnData {

    @Shadow
    public World world;
    @Shadow
    public double posX;
    @Shadow
    public double posY;
    @Shadow
    public double posZ;

    @Unique
    @Nullable
    private BlockPos mcpatcher$spawnPos;
    @Unique
    @Nullable
    private Biome mcpatcher$spawnBiome;
    @Unique
    private int mcpatcher$soundSuffix;

    @Override
    public void mcpatcher$captureSpawn() {
        if (mcpatcher$spawnPos != null || world == null) {
            return;
        }
        BlockPos pos = new BlockPos(posX, posY, posZ);
        mcpatcher$spawnPos = pos;
        mcpatcher$spawnBiome = world.isBlockLoaded(pos) ? world.getBiome(pos) : null;
    }

    @Override
    @Nullable
    public BlockPos mcpatcher$getSpawnPos() {
        return mcpatcher$spawnPos;
    }

    @Override
    @Nullable
    public Biome mcpatcher$getSpawnBiome() {
        if (mcpatcher$spawnBiome == null && mcpatcher$spawnPos != null && world != null
                && world.isBlockLoaded(mcpatcher$spawnPos)) {
            mcpatcher$spawnBiome = world.getBiome(mcpatcher$spawnPos);
        }
        return mcpatcher$spawnBiome;
    }

    @Override
    public int mcpatcher$getSoundSuffix() {
        return mcpatcher$soundSuffix;
    }

    @Override
    public void mcpatcher$setSoundSuffix(int suffix) {
        mcpatcher$soundSuffix = suffix;
    }
}
