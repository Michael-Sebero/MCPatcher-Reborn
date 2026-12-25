package com.michaelsebero.mcpatcher.sky;

import net.minecraft.world.World;

/** The time that drives a layer's fades and even rotation: the time of day, the game time or a fixed tick. */
final class SkyClock {

    static final SkyClock DAY = new SkyClock(-1);
    static final SkyClock GAME = new SkyClock(-1);

    private final int fixed;

    private SkyClock(int fixed) {
        this.fixed = fixed;
    }

    /** @throws IllegalArgumentException if the text is not {@code day}, {@code game}, a tick or {@code hh:mm} */
    static SkyClock parse(String text) {
        switch (text) {
            case "day":
                return DAY;
            case "game":
                return GAME;
            default:
                int time = Keyframes.time(text);
                if (time < 0) {
                    throw new IllegalArgumentException("'" + text + "' is not day, game or a time");
                }
                return new SkyClock(time);
        }
    }

    long ticks(World world) {
        if (fixed >= 0) {
            return fixed;
        }
        return this == GAME ? world.getTotalWorldTime() : world.getWorldTime();
    }

    double smoothTicks(World world, float partialTicks) {
        boolean running = this == GAME || this == DAY && world.getGameRules().getBoolean("doDaylightCycle");
        return ticks(world) + (running ? partialTicks : 0.0);
    }
}
