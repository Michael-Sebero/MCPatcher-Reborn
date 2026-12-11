package com.michaelsebero.mcpatcher.random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldNameable;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;

/** The thing whose random variant is chosen: an entity or a block entity. */
public final class Subject {

    @Nullable
    private final Entity entity;
    @Nullable
    private final TileEntity tile;

    private Subject(@Nullable Entity entity, @Nullable TileEntity tile) {
        this.entity = entity;
        this.tile = tile;
    }

    public static Subject of(Entity entity) {
        return new Subject(entity, null);
    }

    public static Subject of(TileEntity tile) {
        return new Subject(null, tile);
    }

    @Nullable
    public Entity getEntity() {
        return entity;
    }

    @Nullable
    public TileEntity getTile() {
        return tile;
    }

    /** A stable non-negative number for this subject; equal for the same entity across sessions. */
    public int randomId() {
        if (entity != null) {
            return (int) (entity.getUniqueID().getLeastSignificantBits() & Integer.MAX_VALUE);
        }
        if (tile != null) {
            BlockPos pos = tile.getPos();
            long h = pos.getX() * 0x9E3779B97F4A7C15L ^ pos.getY() * 0xC2B2AE3D27D4EB4FL ^ pos.getZ() * 0x165667B19E3779F9L;
            h ^= h >>> 31;
            h *= 0xBF58476D1CE4E5B9L;
            h ^= h >>> 29;
            return (int) (h & Integer.MAX_VALUE);
        }
        return 0;
    }

    @Nullable
    public World world() {
        if (entity != null) {
            return entity.world;
        }
        return tile != null ? tile.getWorld() : null;
    }

    @Nullable
    public BlockPos spawnPos() {
        if (entity instanceof SpawnData) {
            SpawnData data = (SpawnData) entity;
            data.mcpatcher$captureSpawn();
            BlockPos pos = data.mcpatcher$getSpawnPos();
            return pos != null ? pos : new BlockPos(entity);
        }
        if (entity != null) {
            return new BlockPos(entity);
        }
        return tile != null ? tile.getPos() : null;
    }

    @Nullable
    public Biome spawnBiome() {
        if (entity instanceof SpawnData) {
            SpawnData data = (SpawnData) entity;
            data.mcpatcher$captureSpawn();
            Biome biome = data.mcpatcher$getSpawnBiome();
            if (biome != null) {
                return biome;
            }
        }
        World world = world();
        BlockPos pos = spawnPos();
        return world != null && pos != null ? world.getBiome(pos) : null;
    }

    /** @return the custom name, or {@code null} if the subject has none */
    @Nullable
    public String customName() {
        if (entity != null) {
            return entity.hasCustomName() ? entity.getCustomNameTag() : null;
        }
        if (tile instanceof IWorldNameable && ((IWorldNameable) tile).hasCustomName()) {
            return ((IWorldNameable) tile).getName();
        }
        return null;
    }

    @Nullable
    private net.minecraft.nbt.NBTTagCompound nbt;

    /** The subject's saved NBT, written once per subject; {@code null} if it cannot be written. */
    @Nullable
    public net.minecraft.nbt.NBTTagCompound nbt() {
        if (nbt == null) {
            try {
                if (entity != null) {
                    nbt = entity.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
                } else if (tile != null) {
                    nbt = tile.writeToNBT(new net.minecraft.nbt.NBTTagCompound());
                }
            } catch (RuntimeException e) {
                return null;
            }
        }
        return nbt;
    }

    @Nullable
    public EntityLivingBase living() {
        return entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null;
    }
}
