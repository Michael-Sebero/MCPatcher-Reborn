package com.michaelsebero.mcpatcher.anim;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.annotation.Nullable;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Custom Animations ({@code optifine/anim/*.properties}): copies frames of a source strip into a
 * rectangle of any loaded texture every tick.
 * <pre>
 * from=./flame.png          frames stacked vertically, scaled to width w
 * to=textures/entity/blaze.png
 * x=0  y=0  w=16  h=16      target rectangle
 * duration=2                ticks per frame (default 1)
 * tile.N=&lt;frame&gt;  duration.N=&lt;ticks&gt;   explicit frame order
 * interpolate=true  skip=2  blend between frames, every n ticks
 * </pre>
 */
public final class TextureAnimations {

    private static final String[] DIRS = {"optifine/anim", "mcpatcher/anim"};

    private static volatile List<Animation> animations = Collections.emptyList();

    private TextureAnimations() {
    }

    public static void reload() {
        animations = Collections.emptyList();
        if (!MCPConfig.customAnimations) {
            return;
        }
        List<Animation> list = new ArrayList<>();
        for (String dir : DIRS) {
            for (ResourceLocation file : Resources.list(dir, ".properties")) {
                Properties p = Resources.properties(file);
                if (p == null) {
                    continue;
                }
                Animation animation = Animation.load(file, p);
                if (animation != null) {
                    list.add(animation);
                }
            }
        }
        if (!list.isEmpty()) {
            MCPLog.info("Loaded {} custom texture animations", list.size());
        }
        animations = list;
    }

    /** Advances every animation by one tick and uploads changed frames. Render thread only. */
    public static void tick() {
        List<Animation> list = animations;
        if (list.isEmpty()) {
            return;
        }
        for (Animation animation : list) {
            try {
                animation.tick();
            } catch (RuntimeException e) {
                MCPLog.warnOnce("anim:" + animation.source, "Animation " + animation.source + " failed: " + e);
            }
        }
    }

    private static final class Animation {
        final ResourceLocation source;
        final ResourceLocation target;
        final int x;
        final int y;
        final int width;
        final int height;
        final int[][] frames;
        final int[] order;
        final int[] durations;
        final boolean interpolate;
        final int skip;
        final IntBuffer buffer;

        int index;
        int counter;
        int lastTextureId = -1;

        private Animation(ResourceLocation source, ResourceLocation target, int x, int y, int width, int height,
                          int[][] frames, int[] order, int[] durations, boolean interpolate, int skip) {
            this.source = source;
            this.target = target;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.frames = frames;
            this.order = order;
            this.durations = durations;
            this.interpolate = interpolate;
            this.skip = skip;
            this.buffer = GLAllocation.createDirectIntBuffer(width * height);
        }

        @Nullable
        static Animation load(ResourceLocation file, Properties p) {
            String from = p.getProperty("from");
            String to = p.getProperty("to");
            int x = Parse.integer(p.getProperty("x"), -1);
            int y = Parse.integer(p.getProperty("y"), -1);
            int w = Parse.integer(p.getProperty("w"), -1);
            int h = Parse.integer(p.getProperty("h"), -1);
            if (from == null || to == null || x < 0 || y < 0 || w <= 0 || h <= 0) {
                MCPLog.warn("{}: from, to, x, y, w and h are required", file);
                return null;
            }
            ResourceLocation source = Resources.resolve(from, file, ".png");
            ResourceLocation target = Resources.resolve(to, file, ".png");
            BufferedImage strip = Resources.image(source);
            if (strip == null) {
                MCPLog.warn("{}: source {} not found", file, source);
                return null;
            }
            if (strip.getWidth() != w) {
                int scaledHeight = Math.max(1, strip.getHeight() * w / strip.getWidth());
                BufferedImage scaled = new BufferedImage(w, scaledHeight, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = scaled.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(strip, 0, 0, w, scaledHeight, null);
                g.dispose();
                strip = scaled;
            }
            int count = strip.getHeight() / h;
            if (count <= 0 || strip.getHeight() % h != 0) {
                MCPLog.warn("{}: source height {} is not a multiple of h={}", file, strip.getHeight(), h);
                if (count <= 0) {
                    return null;
                }
            }
            BufferedImage targetImage = Resources.image(target);
            if (targetImage == null) {
                MCPLog.warn("{}: target {} not found", file, target);
                return null;
            }
            if (x + w > targetImage.getWidth() || y + h > targetImage.getHeight()) {
                MCPLog.warn("{}: rectangle lies outside {}", file, target);
                return null;
            }
            int[][] frames = new int[count][];
            for (int i = 0; i < count; i++) {
                frames[i] = strip.getRGB(0, i * h, w, h, null, 0, w);
            }
            int length = count;
            if (p.getProperty("tile.0") != null) {
                length = 0;
                while (p.getProperty("tile." + length) != null) {
                    length++;
                }
            }
            int defaultDuration = Math.max(1, Parse.integer(p.getProperty("duration"), 1));
            int[] order = new int[length];
            int[] durations = new int[length];
            for (int i = 0; i < length; i++) {
                int tile = Parse.integer(p.getProperty("tile." + i), i);
                order[i] = tile >= 0 && tile < count ? tile : 0;
                durations[i] = Math.max(1, Parse.integer(p.getProperty("duration." + i), defaultDuration));
            }
            return new Animation(source, target, x, y, w, h, frames, order, durations,
                    Parse.bool(p.getProperty("interpolate"), false), Parse.integer(p.getProperty("skip"), 0));
        }

        void tick() {
            ITextureObject texture = Minecraft.getMinecraft().getTextureManager().getTexture(target);
            if (texture == null) {
                return;
            }
            int id = texture.getGlTextureId();
            boolean dirty = id != lastTextureId;
            counter++;
            if (counter >= durations[index]) {
                counter = 0;
                index = (index + 1) % order.length;
                dirty = true;
            } else if (interpolate && (skip <= 1 || counter % skip == 0)) {
                dirty = true;
            }
            if (!dirty) {
                return;
            }
            lastTextureId = id;
            int[] current = frames[order[index]];
            buffer.clear();
            if (interpolate && counter > 0) {
                int[] next = frames[order[(index + 1) % order.length]];
                float t = (float) counter / durations[index];
                for (int i = 0; i < current.length; i++) {
                    buffer.put(mix(current[i], next[i], t));
                }
            } else {
                buffer.put(current);
            }
            buffer.flip();
            GlStateManager.bindTexture(id);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, width, height,
                    GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
        }

        private static int mix(int a, int b, float t) {
            int result = 0;
            for (int shift = 0; shift < 32; shift += 8) {
                int ca = a >>> shift & 255;
                int cb = b >>> shift & 255;
                result |= ((int) (ca + (cb - ca) * t) & 255) << shift;
            }
            return result;
        }
    }
}
