package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.util.BiomeMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.Properties;

/**
 * One sky layer ({@code optifine/sky/world<N>/sky<M>.properties}): a 3x2 cube-map texture drawn
 * around the camera that fades in and out over the day.
 */
final class SkyLayer {

    private static final int DAY = 24000;

    enum Blend {
        ALPHA, ADD, SUBTRACT, MULTIPLY, DODGE, BURN, SCREEN, OVERLAY, REPLACE
    }

    final ResourceLocation source;
    private final boolean timed;
    private final int startFadeIn;
    private final int endFadeIn;
    private final int startFadeOut;
    private final int endFadeOut;
    private final Blend blend;
    private final boolean rotate;
    private final float speed;
    private final float[] axis;
    @Nullable
    private final RangeList days;
    private final int daysLoop;
    private final boolean clear;
    private final boolean rain;
    private final boolean thunder;
    @Nullable
    private final BiomeMatcher biomes;
    @Nullable
    private final RangeList heights;
    private final float transition;

    private float smoothPosition = -1.0F;
    private long lastSmoothTime;
    private World lastWorld;

    private SkyLayer(ResourceLocation source, boolean timed, int startFadeIn, int endFadeIn, int startFadeOut,
                     int endFadeOut, Blend blend, boolean rotate, float speed, float[] axis, @Nullable RangeList days,
                     int daysLoop, boolean clear, boolean rain, boolean thunder, @Nullable BiomeMatcher biomes,
                     @Nullable RangeList heights, float transition) {
        this.source = source;
        this.timed = timed;
        this.startFadeIn = startFadeIn;
        this.endFadeIn = endFadeIn;
        this.startFadeOut = startFadeOut;
        this.endFadeOut = endFadeOut;
        this.blend = blend;
        this.rotate = rotate;
        this.speed = speed;
        this.axis = axis;
        this.days = days;
        this.daysLoop = daysLoop;
        this.clear = clear;
        this.rain = rain;
        this.thunder = thunder;
        this.biomes = biomes;
        this.heights = heights;
        this.transition = transition;
    }

    @Nullable
    static SkyLayer parse(ResourceLocation file, Properties p) {
        String base = Resources.baseName(file.getPath());
        ResourceLocation source = Resources.resolve(p.getProperty("source", base + ".png"), file, ".png");
        if (!Resources.exists(source)) {
            MCPLog.warn("{}: sky texture {} not found", file, source);
            return null;
        }
        int startFadeIn = Parse.timeOfDay(p.getProperty("startFadeIn"), -1);
        int endFadeIn = Parse.timeOfDay(p.getProperty("endFadeIn"), -1);
        int startFadeOut = Parse.timeOfDay(p.getProperty("startFadeOut"), -1);
        int endFadeOut = Parse.timeOfDay(p.getProperty("endFadeOut"), -1);
        boolean timed = startFadeIn >= 0 || endFadeIn >= 0 || endFadeOut >= 0;
        if (timed) {
            if (startFadeIn < 0 || endFadeIn < 0 || endFadeOut < 0) {
                MCPLog.warn("{}: startFadeIn, endFadeIn and endFadeOut are all required", file);
                return null;
            }
            int fadeIn = norm(endFadeIn - startFadeIn);
            if (startFadeOut < 0) {
                startFadeOut = norm(endFadeOut - fadeIn);
                if (between(startFadeOut, startFadeIn, endFadeIn)) {
                    startFadeOut = endFadeIn;
                }
            }
            int sum = fadeIn + norm(startFadeOut - endFadeIn) + norm(endFadeOut - startFadeOut)
                    + norm(startFadeIn - endFadeOut);
            if (sum != DAY) {
                MCPLog.warn("{}: fade times do not add up to a full day ({})", file, sum);
                return null;
            }
        }
        Blend blend = Blend.ADD;
        String b = p.getProperty("blend");
        if (b != null) {
            try {
                blend = Blend.valueOf(b.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                MCPLog.warn("{}: unknown blend '{}'", file, b);
            }
        }
        float speed = Parse.decimal(p.getProperty("speed"), 1.0F);
        if (speed < 0.0F) {
            MCPLog.warn("{}: invalid speed {}", file, speed);
            return null;
        }
        float[] axis = {1.0F, 0.0F, 0.0F};
        String[] axisTokens = Parse.tokens(p.getProperty("axis"));
        if (axisTokens.length == 3) {
            // OptiFine order: x y z, but the cube is drawn in a rotated frame
            float x = Parse.decimal(axisTokens[0], 0.0F);
            float y = Parse.decimal(axisTokens[1], 0.0F);
            float z = Parse.decimal(axisTokens[2], 0.0F);
            if (x * x + y * y + z * z > 1.0E-6F) {
                axis = new float[]{z, y, -x};
            }
        }
        int daysLoop = Parse.integer(p.getProperty("daysLoop"), 8);
        if (daysLoop <= 0) {
            daysLoop = 8;
        }
        String weather = p.getProperty("weather", "clear").toLowerCase(Locale.ROOT);
        String days = p.getProperty("days");
        String heights = p.getProperty("heights");
        String biomes = p.getProperty("biomes");
        return new SkyLayer(source, timed, startFadeIn, endFadeIn, startFadeOut, endFadeOut, blend,
                Parse.bool(p.getProperty("rotate"), true), speed, axis,
                days == null ? null : RangeList.parse(days), daysLoop,
                weather.contains("clear"), weather.contains("rain"), weather.contains("thunder"),
                biomes == null ? null : BiomeMatcher.parse(biomes),
                heights == null ? null : RangeList.parse(heights),
                Math.max(0.0F, Parse.decimal(p.getProperty("transition"), 1.0F)));
    }

    private static int norm(int time) {
        return Math.floorMod(time, DAY);
    }

    private static boolean between(int time, int start, int end) {
        return start <= end ? time >= start && time <= end : time >= start || time <= end;
    }

    boolean isActive(World world, int timeOfDay) {
        if (world != lastWorld) {
            lastWorld = world;
            smoothPosition = -1.0F;
        }
        if (timed && between(timeOfDay, endFadeOut, startFadeIn) && endFadeOut != startFadeIn) {
            return false;
        }
        if (days != null) {
            long t = world.getWorldTime() - (timed ? startFadeIn : 0);
            long loop = (long) DAY * daysLoop;
            t = Math.floorMod(t, loop);
            int day = (int) (t / DAY);
            return days.contains(day % daysLoop);
        }
        return true;
    }

    private float fade(int timeOfDay) {
        if (!timed) {
            return 1.0F;
        }
        if (between(timeOfDay, startFadeIn, endFadeIn)) {
            int length = norm(endFadeIn - startFadeIn);
            return length == 0 ? 1.0F : (float) norm(timeOfDay - startFadeIn) / length;
        }
        if (between(timeOfDay, endFadeIn, startFadeOut)) {
            return 1.0F;
        }
        if (between(timeOfDay, startFadeOut, endFadeOut)) {
            int length = norm(endFadeOut - startFadeOut);
            return length == 0 ? 0.0F : 1.0F - (float) norm(timeOfDay - startFadeOut) / length;
        }
        return 0.0F;
    }

    private float weather(float rainStrength, float thunderStrength) {
        float f = 0.0F;
        if (clear) {
            f += 1.0F - rainStrength;
        }
        if (rain) {
            f += rainStrength - thunderStrength;
        }
        if (thunder) {
            f += thunderStrength;
        }
        return Math.max(0.0F, Math.min(1.0F, f));
    }

    private float position(World world) {
        if (biomes == null && heights == null) {
            return 1.0F;
        }
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        float target = 0.0F;
        if (viewer != null) {
            BlockPos pos = new BlockPos(viewer);
            boolean ok = (biomes == null || biomes.matches(world.getBiome(pos)))
                    && (heights == null || heights.contains(pos.getY()));
            target = ok ? 1.0F : 0.0F;
        }
        long now = System.currentTimeMillis();
        if (smoothPosition < 0.0F || transition <= 0.0F) {
            smoothPosition = target;
        } else {
            float step = (now - lastSmoothTime) / 1000.0F / transition;
            if (smoothPosition < target) {
                smoothPosition = Math.min(target, smoothPosition + step);
            } else {
                smoothPosition = Math.max(target, smoothPosition - step);
            }
        }
        lastSmoothTime = now;
        return smoothPosition;
    }

    void render(World world, int timeOfDay, float celestialAngle, float rainStrength, float thunderStrength) {
        float brightness = position(world) * weather(rainStrength, thunderStrength) * fade(timeOfDay);
        brightness = Math.max(0.0F, Math.min(1.0F, brightness));
        if (brightness < 1.0E-4F) {
            return;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(source);
        setupBlend(blend, brightness);
        GlStateManager.pushMatrix();
        if (rotate) {
            float offset = 0.0F;
            if (speed != Math.round(speed)) {
                long day = (world.getWorldTime() + 18000L) / DAY;
                offset = (float) ((day * (double) (speed % 1.0F)) % 1.0);
            }
            GlStateManager.rotate(360.0F * (offset + celestialAngle * speed), axis[0], axis[1], axis[2]);
        }
        Tessellator tessellator = Tessellator.getInstance();
        GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(-90.0F, 0.0F, 0.0F, 1.0F);
        side(tessellator, 4);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
        side(tessellator, 1);
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F);
        side(tessellator, 0);
        GlStateManager.popMatrix();
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        side(tessellator, 5);
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        side(tessellator, 2);
        GlStateManager.rotate(90.0F, 0.0F, 0.0F, 1.0F);
        side(tessellator, 3);
        GlStateManager.popMatrix();
    }

    private static void side(Tessellator tessellator, int side) {
        BufferBuilder buffer = tessellator.getBuffer();
        double u = side % 3 / 3.0;
        double v = side / 3 / 2.0;
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(-100.0, -100.0, -100.0).tex(u, v).endVertex();
        buffer.pos(-100.0, -100.0, 100.0).tex(u, v + 0.5).endVertex();
        buffer.pos(100.0, -100.0, 100.0).tex(u + 1.0 / 3.0, v + 0.5).endVertex();
        buffer.pos(100.0, -100.0, -100.0).tex(u + 1.0 / 3.0, v).endVertex();
        tessellator.draw();
    }

    static void setupBlend(Blend blend, float brightness) {
        if (blend == Blend.REPLACE) {
            GlStateManager.enableAlpha();
            GlStateManager.disableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, brightness);
            GlStateManager.enableTexture2D();
            return;
        }
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        switch (blend) {
            case ALPHA:
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GlStateManager.color(1.0F, 1.0F, 1.0F, brightness);
                break;
            case ADD:
                GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                GlStateManager.color(1.0F, 1.0F, 1.0F, brightness);
                break;
            case SUBTRACT:
                GlStateManager.blendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ZERO);
                GlStateManager.color(brightness, brightness, brightness, 1.0F);
                break;
            case MULTIPLY:
                GlStateManager.blendFunc(GL11.GL_DST_COLOR, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GlStateManager.color(brightness, brightness, brightness, brightness);
                break;
            case DODGE:
                GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
                GlStateManager.color(brightness, brightness, brightness, 1.0F);
                break;
            case BURN:
                GlStateManager.blendFunc(GL11.GL_ZERO, GL11.GL_ONE_MINUS_SRC_COLOR);
                GlStateManager.color(brightness, brightness, brightness, 1.0F);
                break;
            case SCREEN:
                GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_COLOR);
                GlStateManager.color(brightness, brightness, brightness, 1.0F);
                break;
            case OVERLAY:
                GlStateManager.blendFunc(GL11.GL_DST_COLOR, GL11.GL_SRC_COLOR);
                GlStateManager.color(brightness, brightness, brightness, 1.0F);
                break;
            default:
                break;
        }
        GlStateManager.enableTexture2D();
    }
}
