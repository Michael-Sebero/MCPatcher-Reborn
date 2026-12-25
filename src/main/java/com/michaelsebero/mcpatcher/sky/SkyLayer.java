package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * One sky layer ({@code optifine/sky/world<N>/sky<M>.properties}). OptiFine's layers are a 3x2
 * cube-map texture around the camera that fades in and out over the day. The other types and
 * properties are extensions, see the README.
 */
final class SkyLayer {

    private static final int DAY = 24000;
    private static final int NONE = -1;

    enum Type {
        SKYBOX, COLOR, END, DECORATIONS
    }

    final SkyConditions conditions;

    private final Type type;
    private final ResourceLocation source;
    private final SpriteSheet sheet;
    private final SkyRegion region;
    private final SkyPainter.Blend blend;
    private final int color;
    private final float alpha;

    private final SkyClock clock;
    @Nullable
    private final Keyframes fade;
    private final boolean timed;
    private int startFadeIn;
    private int endFadeIn;
    private int startFadeOut;
    private int endFadeOut;
    @Nullable
    private final RangeList days;
    private final int daysLoop;

    private final boolean rotate;
    private final boolean evenRotation;
    private final float speed;
    private final Keyframes axis;
    @Nullable
    private final Keyframes rotation;

    private final boolean showSun;
    private final boolean showMoon;
    private final boolean showStars;
    private final ResourceLocation sun;
    private final ResourceLocation moon;

    final boolean hideSun;
    final boolean hideMoon;
    final boolean hideSunset;
    final int fogColor;
    final int voidColor;
    final float voidOpacity;

    private float visibility;

    private SkyLayer(ResourceLocation file, Properties p) {
        type = option(p, "type", Type.class, Type.SKYBOX);
        source = texture(file, p, "source", Resources.baseName(file.getPath()) + ".png");
        sheet = sheet(p);
        region = p.containsKey("region") ? SkyRegion.parse(p.getProperty("region")) : SkyRegion.FULL;
        blend = blend(file, p);
        color = Parse.color(p.getProperty("color"), 0xFFFFFF);
        alpha = unit(p, "alpha", 1.0F);

        clock = p.containsKey("clock") ? SkyClock.parse(lower(p, "clock")) : SkyClock.DAY;
        fade = p.containsKey("fade")
                ? Keyframes.parse(p.getProperty("fade"), 1, positive(p, "fadeDuration", DAY)) : null;
        timed = fade == null && readFadeTimes(p);
        days = RangeList.parse(p.getProperty("days"));
        int loop = Parse.integer(p.getProperty("daysLoop"), 8);
        daysLoop = loop > 0 ? loop : 8;

        rotate = Parse.bool(p.getProperty("rotate"), type != Type.END);
        evenRotation = clock != SkyClock.DAY || evenRotation(p);
        speed = Parse.decimal(p.getProperty("speed"), 1.0F);
        if (speed < 0.0F) {
            throw new IllegalArgumentException("invalid speed " + speed);
        }
        int rotationDuration = positive(p, "rotationDuration", DAY);
        axis = axis(p, rotationDuration);
        rotation = p.containsKey("rotation")
                ? Keyframes.parse(p.getProperty("rotation"), 3, rotationDuration) : null;

        showSun = Parse.bool(p.getProperty("showSun"), false);
        showMoon = Parse.bool(p.getProperty("showMoon"), false);
        showStars = Parse.bool(p.getProperty("showStars"), false);
        sun = texture(file, p, "sun", "textures/environment/sun.png");
        moon = texture(file, p, "moon", "textures/environment/moon_phases.png");

        String[] hidden = Parse.tokens(lower(p, "hide"));
        hideSun = contains(hidden, "sun");
        hideMoon = contains(hidden, "moon");
        hideSunset = contains(hidden, "sunset");
        fogColor = Parse.color(p.getProperty("fogColor"), NONE);
        voidColor = Parse.color(p.getProperty("voidColor"), NONE);
        voidOpacity = unit(p, "voidOpacity", 1.0F);

        conditions = new SkyConditions(file, p);
    }

    /** @return the layer, or {@code null} if the file is invalid */
    @Nullable
    static SkyLayer parse(ResourceLocation file, Properties p) {
        SkyLayer layer;
        try {
            layer = new SkyLayer(file, p);
        } catch (IllegalArgumentException e) {
            MCPLog.warn("{}: {}", file, e.getMessage());
            return null;
        }
        if (layer.type == Type.SKYBOX && !Resources.exists(layer.source)) {
            MCPLog.warn("{}: sky texture {} not found", file, layer.source);
            return null;
        }
        return layer;
    }

    // ---------------------------------------------------------------- parsing

    private static String lower(Properties p, String key) {
        return p.getProperty(key, "").trim().toLowerCase(Locale.ROOT);
    }

    private static <E extends Enum<E>> E option(Properties p, String key, Class<E> values, E fallback) {
        String value = lower(p, key);
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Enum.valueOf(values, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown " + key + " '" + value + "'");
        }
    }

    private SkyPainter.Blend blend(ResourceLocation file, Properties p) {
        SkyPainter.Blend fallback = type == Type.COLOR || type == Type.END
                ? SkyPainter.Blend.ALPHA : SkyPainter.Blend.ADD;
        if (lower(p, "blend").equals("normal")) {
            return SkyPainter.Blend.ALPHA;
        }
        try {
            return option(p, "blend", SkyPainter.Blend.class, fallback);
        } catch (IllegalArgumentException e) {
            MCPLog.warn("{}: {}", file, e.getMessage());
            return fallback;
        }
    }

    private static ResourceLocation texture(ResourceLocation file, Properties p, String key, String fallback) {
        return Resources.resolve(p.getProperty(key, fallback), file, ".png");
    }

    private static float unit(Properties p, String key, float fallback) {
        return Math.max(0.0F, Math.min(1.0F, Parse.decimal(p.getProperty(key), fallback)));
    }

    private static int positive(Properties p, String key, int fallback) {
        int value = Parse.integer(p.getProperty(key), fallback);
        if (value <= 0) {
            throw new IllegalArgumentException(key + " must be 1 or more");
        }
        return value;
    }

    private static boolean contains(String[] tokens, String token) {
        for (String t : tokens) {
            if (t.equals(token)) {
                return true;
            }
        }
        return false;
    }

    private static SpriteSheet sheet(Properties p) {
        int columns = positive(p, "columns", 1);
        int rows = positive(p, "rows", 1);
        if ((long) columns * rows > 65536L) {
            throw new IllegalArgumentException("too many animation frames");
        }
        if (columns * rows == 1) {
            return SpriteSheet.STILL;
        }
        Map<Integer, Long> durations = new HashMap<>();
        for (int i = 1; i <= columns * rows; i++) {
            if (p.containsKey("frameDuration." + i)) {
                durations.put(i, (long) positive(p, "frameDuration." + i, 1));
            }
        }
        return new SpriteSheet(columns, rows, positive(p, "frameDuration", 50), durations,
                Parse.bool(p.getProperty("interpolate"), false));
    }

    private static boolean evenRotation(Properties p) {
        String mode = lower(p, "rotateMode");
        if (!mode.isEmpty() && !mode.equals("sun") && !mode.equals("even")) {
            throw new IllegalArgumentException("unknown rotateMode '" + mode + "'");
        }
        return mode.equals("even");
    }

    private static Keyframes axis(Properties p, int duration) {
        String text = p.getProperty("axis");
        if (text != null && text.indexOf('=') >= 0) {
            return Keyframes.parse(text, 3, duration);
        }
        String[] tokens = Parse.tokens(text);
        if (tokens.length == 3) {
            float x = Parse.decimal(tokens[0], 0.0F);
            float y = Parse.decimal(tokens[1], 0.0F);
            float z = Parse.decimal(tokens[2], 0.0F);
            if (x * x + y * y + z * z > 1.0E-6F) {
                return Keyframes.constant(x, y, z);
            }
        }
        return Keyframes.constant(0.0F, 0.0F, 1.0F);
    }

    /** @return whether the layer has OptiFine's fade times */
    private boolean readFadeTimes(Properties p) {
        startFadeIn = Parse.timeOfDay(p.getProperty("startFadeIn"), -1);
        endFadeIn = Parse.timeOfDay(p.getProperty("endFadeIn"), -1);
        startFadeOut = Parse.timeOfDay(p.getProperty("startFadeOut"), -1);
        endFadeOut = Parse.timeOfDay(p.getProperty("endFadeOut"), -1);
        if (startFadeIn < 0 && endFadeIn < 0 && endFadeOut < 0) {
            return false;
        }
        if (startFadeIn < 0 || endFadeIn < 0 || endFadeOut < 0) {
            throw new IllegalArgumentException("startFadeIn, endFadeIn and endFadeOut are all required");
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
            throw new IllegalArgumentException("fade times do not add up to a full day (" + sum + ")");
        }
        return true;
    }

    private static int norm(long time) {
        return (int) Math.floorMod(time, (long) DAY);
    }

    private static boolean between(int time, int start, int end) {
        return start <= end ? time >= start && time <= end : time >= start || time <= end;
    }

    // ---------------------------------------------------------------- visibility

    /** Works out how visible the layer is in this frame, 0-1. Called once per frame. */
    float update(World world, List<SkyLayer> layers, float partialTicks) {
        float strength = conditions.strength(world, layers, partialTicks);
        long time = clock.ticks(world);
        visibility = isActive(world, norm(time)) ? strength * fade(time) : 0.0F;
        if (visibility < 1.0E-4F) {
            visibility = 0.0F;
        }
        return visibility;
    }

    private boolean isActive(World world, int timeOfDay) {
        if (timed && between(timeOfDay, endFadeOut, startFadeIn) && endFadeOut != startFadeIn) {
            return false;
        }
        if (days == null) {
            return true;
        }
        long time = Math.floorMod(world.getWorldTime() - (timed ? startFadeIn : 0), (long) DAY * daysLoop);
        return days.contains((int) (time / DAY));
    }

    private float fade(long time) {
        if (fade != null) {
            return Math.max(0.0F, Math.min(1.0F, fade.at(time)[0]));
        }
        if (!timed) {
            return 1.0F;
        }
        int timeOfDay = norm(time);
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

    // ---------------------------------------------------------------- drawing

    /** Draws the layer. The model-view matrix has vanilla's quarter turn for the sun applied. */
    void render(World world, float partialTicks) {
        float brightness = visibility * alpha;
        if (brightness < 1.0E-4F) {
            return;
        }
        float red = (color >> 16 & 255) / 255.0F;
        float green = (color >> 8 & 255) / 255.0F;
        float blue = (color & 255) / 255.0F;
        GlStateManager.pushMatrix();
        turn(world, partialTicks);
        switch (type) {
            case COLOR:
                SkyPainter.setup(blend, brightness, red, green, blue);
                SkyPainter.solidBox();
                break;
            case END:
                float dim = 40.0F / 255.0F;
                SkyPainter.setup(blend, brightness, red * dim, green * dim, blue * dim);
                SkyPainter.endBox();
                break;
            case DECORATIONS:
                SkyPainter.setup(blend, brightness, red, green, blue);
                if (showSun) {
                    SkyPainter.sun(sun);
                }
                if (showMoon) {
                    SkyPainter.moon(moon, world.getMoonPhase());
                }
                float stars = showStars ? world.getStarBrightness(partialTicks) : 0.0F;
                if (stars > 0.0F) {
                    SkyPainter.setup(blend, brightness * stars, red * stars, green * stars, blue * stars);
                    GlStateManager.disableTexture2D();
                    ((StarRenderer) Minecraft.getMinecraft().renderGlobal).mcpatcher$drawStars();
                    GlStateManager.enableTexture2D();
                }
                break;
            default:
                SkyPainter.setup(blend, brightness, red, green, blue);
                SkyPainter.texturedBox(source, region, sheet,
                        (world.getTotalWorldTime() + (double) partialTicks) * 50.0);
                break;
        }
        GlStateManager.popMatrix();
    }

    private void turn(World world, float partialTicks) {
        double time = clock.smoothTicks(world, partialTicks);
        if (rotate && speed > 0.0F) {
            float[] a = axis.at(time);
            if (a[0] * a[0] + a[1] * a[1] + a[2] * a[2] > 1.0E-6F) {
                rotate(evenRotation ? evenAngle(time) : sunAngle(world, partialTicks), a[0], a[1], a[2]);
            }
        }
        if (rotation != null) {
            float[] r = rotation.at(time);
            rotate(r[2], 0.0F, 0.0F, 1.0F);
            rotate(r[1], 0.0F, 1.0F, 0.0F);
            rotate(r[0], 1.0F, 0.0F, 0.0F);
        }
    }

    /** Rotates around an axis given in world directions (x east, y up, z south). */
    private static void rotate(float angle, float x, float y, float z) {
        GlStateManager.rotate(angle, z, y, -x);
    }

    /** One turn per day at speed 1, upright at noon like the sun. */
    private float evenAngle(double time) {
        return (float) ((time - 6000.0) / DAY * speed % 1.0 * 360.0);
    }

    private float sunAngle(World world, float partialTicks) {
        float offset = 0.0F;
        if (speed != Math.round(speed)) {
            long day = (world.getWorldTime() + 18000L) / DAY;
            offset = (float) (day * (double) (speed % 1.0F) % 1.0);
        }
        return 360.0F * (offset + world.getCelestialAngle(partialTicks) * speed);
    }
}
