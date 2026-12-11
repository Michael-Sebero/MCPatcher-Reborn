package com.michaelsebero.mcpatcher.colors;

import com.michaelsebero.mcpatcher.util.BlockMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * A biome colormap. Formats:
 * <ul>
 *     <li>{@code vanilla}: 256x256, x = temperature, y = rainfall x temperature (like grass.png);</li>
 *     <li>{@code grid}: x = biome id, y = height ({@code yOffset}, {@code yVariance});</li>
 *     <li>{@code fixed}: one color ({@code color=rrggbb}).</li>
 * </ul>
 */
final class Colormap {

    enum Format {
        VANILLA, GRID, FIXED
    }

    final ResourceLocation source;
    final Format format;
    final int[] pixels;
    final int width;
    final int height;
    final int fixedColor;
    final int yVariance;
    final int yOffset;
    final List<BlockMatcher> blocks;

    private Colormap(ResourceLocation source, Format format, int[] pixels, int width, int height, int fixedColor,
                     int yVariance, int yOffset, List<BlockMatcher> blocks) {
        this.source = source;
        this.format = format;
        this.pixels = pixels;
        this.width = width;
        this.height = height;
        this.fixedColor = fixedColor;
        this.yVariance = yVariance;
        this.yOffset = yOffset;
        this.blocks = blocks;
    }

    /**
     * Loads {@code <base>.properties} and/or {@code <base>.png}.
     *
     * @param base path without extension, e.g. {@code optifine/colormap/grass}
     */
    @Nullable
    static Colormap load(ResourceLocation base, Format defaultFormat) {
        ResourceLocation propertiesFile = new ResourceLocation(base.getNamespace(), base.getPath() + ".properties");
        Properties p = Resources.properties(propertiesFile);
        return load(base, p, defaultFormat);
    }

    @Nullable
    static Colormap load(ResourceLocation base, @Nullable Properties p, Format defaultFormat) {
        ResourceLocation propertiesFile = new ResourceLocation(base.getNamespace(), base.getPath() + ".properties");
        Format format = defaultFormat;
        ResourceLocation image = new ResourceLocation(base.getNamespace(), base.getPath() + ".png");
        int color = -1;
        int yVariance = 0;
        int yOffset = 0;
        List<BlockMatcher> blocks = Collections.emptyList();
        if (p != null) {
            String f = p.getProperty("format");
            if (f != null) {
                try {
                    format = Format.valueOf(f.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    MCPLog.warn("{}: unknown format '{}'", propertiesFile, f);
                }
            }
            String source = p.getProperty("source");
            if (source != null) {
                image = Resources.resolve(source, propertiesFile, ".png");
            }
            color = Parse.color(p.getProperty("color"), -1);
            yVariance = Parse.integer(p.getProperty("yVariance"), 0);
            yOffset = Parse.integer(p.getProperty("yOffset"), 0);
            String blockList = p.getProperty("blocks");
            if (blockList != null) {
                blocks = BlockMatcher.parseList(blockList);
            }
        }
        if (format == Format.FIXED) {
            if (color < 0) {
                BufferedImage img = Resources.image(image);
                if (img == null) {
                    return null;
                }
                color = img.getRGB(0, 0) & 0xFFFFFF;
            }
            return new Colormap(image, Format.FIXED, null, 0, 0, color, 0, 0, blocks);
        }
        BufferedImage img = Resources.image(image);
        if (img == null) {
            if (p != null) {
                MCPLog.warn("{}: colormap image {} not found", propertiesFile, image);
            }
            return null;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        int[] pixels = img.getRGB(0, 0, w, h, null, 0, w);
        MCPLog.debug("Colormap {} ({}x{}, {})", image, w, h, format);
        return new Colormap(image, format, pixels, w, h, -1, yVariance, yOffset, blocks);
    }

    Colormap withBlocks(List<BlockMatcher> matchers) {
        return new Colormap(source, format, pixels, width, height, fixedColor, yVariance, yOffset, matchers);
    }

    int pixel(int x, int y) {
        int px = MathHelper.clamp(x, 0, width - 1);
        int py = MathHelper.clamp(y, 0, height - 1);
        return pixels[py * width + px] & 0xFFFFFF;
    }

    /** The color for one biome sample. */
    int color(@Nullable Biome biome, BlockPos pos) {
        if (format == Format.FIXED) {
            return fixedColor;
        }
        if (biome == null) {
            return pixel(0, 0);
        }
        if (format == Format.GRID) {
            int y = pos.getY() - yOffset;
            if (yVariance > 0) {
                int hash = pos.getX() * 0x2F0B3A49 ^ pos.getZ() * 0x1B873593;
                hash ^= hash >>> 15;
                y += Math.floorMod(hash, yVariance * 2 + 1) - yVariance;
            }
            return pixel(Biome.getIdForBiome(biome), y);
        }
        float temperature = MathHelper.clamp(biome.getTemperature(pos), 0.0F, 1.0F);
        float rainfall = MathHelper.clamp(biome.getRainfall(), 0.0F, 1.0F) * temperature;
        int x = (int) ((1.0F - temperature) * (width - 1));
        int y = (int) ((1.0F - rainfall) * (height - 1));
        return pixel(x, y);
    }

    /** The color at a position, averaged over the surrounding 3x3 biome samples. */
    int blended(IBlockAccess world, BlockPos pos) {
        if (format == Format.FIXED) {
            return fixedColor;
        }
        int r = 0;
        int g = 0;
        int b = 0;
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                sample.setPos(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
                int c = color(world.getBiome(sample), sample);
                r += c >> 16 & 255;
                g += c >> 8 & 255;
                b += c & 255;
            }
        }
        return (r / 9) << 16 | (g / 9) << 8 | (b / 9);
    }

    /** Color by a column index (redstone power, stem age). */
    int indexed(int index) {
        if (format == Format.FIXED) {
            return fixedColor;
        }
        return pixel(index, 0);
    }
}
