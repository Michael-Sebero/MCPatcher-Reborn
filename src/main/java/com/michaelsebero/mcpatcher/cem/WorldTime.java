package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.expr.TimeSource;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

/** {@code time} = (total world time mod 24000) + partial ticks, or 0 without a world (spec 7.3). */
public final class WorldTime implements TimeSource {

    public static final WorldTime INSTANCE = new WorldTime();

    private static final long DAY_TICKS = 24000L;

    private WorldTime() {
    }

    @Override
    public float time() {
        Minecraft minecraft = Minecraft.getMinecraft();
        World world = minecraft == null ? null : minecraft.world;
        if (world == null) {
            return 0.0F;
        }
        return (float) (world.getTotalWorldTime() % DAY_TICKS) + minecraft.getRenderPartialTicks();
    }
}
