package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Custom Sky: layered sky boxes per dimension ({@code optifine/sky/world<N>/sky<M>.properties})
 * and sun/moon texture replacements ({@code optifine/sky/world0/sun.png}, {@code moon_phases.png}).
 */
public final class CustomSky {

    private static final String[] DIRS = {"optifine/sky/", "mcpatcher/sky/"};
    private static final Pattern WORLD = Pattern.compile("world(-?\\d{1,9})/sky\\d+\\.properties");
    private static final ResourceLocation SUN = new ResourceLocation("textures/environment/sun.png");
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");

    private static volatile Map<Integer, List<SkyLayer>> layers = Collections.emptyMap();
    private static volatile Map<ResourceLocation, ResourceLocation> textures = Collections.emptyMap();

    // What the visible layers do to the vanilla sky in this frame.
    private static float hideSun;
    private static float hideMoon;
    private static float hideSunset;
    private static float voidOpacity = 1.0F;
    private static final Tint FOG = new Tint();
    private static final Tint VOID = new Tint();

    private CustomSky() {
    }

    public static void reload() {
        layers = Collections.emptyMap();
        textures = Collections.emptyMap();
        if (!MCPConfig.customSky) {
            return;
        }
        Map<Integer, List<SkyLayer>> found = new HashMap<>();
        for (int dim : dimensions()) {
            for (String dir : DIRS) {
                List<SkyLayer> list = load(dir + "world" + dim + "/sky");
                if (!list.isEmpty()) {
                    found.put(dim, list);
                    MCPLog.debug("Custom sky: {} layers for dimension {}", list.size(), dim);
                    break;
                }
            }
        }
        layers = found;

        Map<ResourceLocation, ResourceLocation> tex = new HashMap<>();
        for (String dir : DIRS) {
            ResourceLocation sun = new ResourceLocation(dir + "world0/sun.png");
            ResourceLocation moon = new ResourceLocation(dir + "world0/moon_phases.png");
            if (!tex.containsKey(SUN) && Resources.exists(sun)) {
                tex.put(SUN, sun);
            }
            if (!tex.containsKey(MOON) && Resources.exists(moon)) {
                tex.put(MOON, moon);
            }
        }
        textures = tex;
    }

    /** The vanilla dimensions and every other one a resource pack has a sky for. */
    private static Iterable<Integer> dimensions() {
        TreeSet<Integer> dimensions = new TreeSet<>();
        Collections.addAll(dimensions, -1, 0, 1);
        for (String dir : DIRS) {
            for (ResourceLocation file : Resources.list(dir, ".properties")) {
                Matcher matcher = WORLD.matcher(file.getPath().substring(dir.length()));
                if (matcher.matches()) {
                    dimensions.add(Integer.parseInt(matcher.group(1)));
                }
            }
        }
        return dimensions;
    }

    private static List<SkyLayer> load(String prefix) {
        List<SkyLayer> list = new ArrayList<>();
        int misses = 0;
        for (int i = 1; i < 1000 && misses < 10; i++) {
            ResourceLocation file = new ResourceLocation(prefix + i + ".properties");
            Properties p = Resources.properties(file);
            if (p == null) {
                misses++;
                continue;
            }
            misses = 0;
            SkyLayer layer = SkyLayer.parse(file, p);
            if (layer != null) {
                list.add(layer);
            }
        }
        return list;
    }

    public static boolean hasTextureOverrides() {
        return !textures.isEmpty();
    }

    public static ResourceLocation redirect(ResourceLocation location) {
        ResourceLocation replacement = textures.get(location);
        return replacement != null ? replacement : location;
    }

    public static boolean hasLayers(World world) {
        return layersOf(world) != null;
    }

    /** Like OptiFine, a dimension without its own sky uses the one of its dimension type. */
    @Nullable
    private static List<SkyLayer> layersOf(World world) {
        if (layers.isEmpty()) {
            return null;
        }
        List<SkyLayer> list = layers.get(world.provider.getDimension());
        return list != null ? list : layers.get(world.provider.getDimensionType().getId());
    }

    /** Evaluates the layers for this frame. Called before the fog color is computed. */
    public static void update(World world, float partialTicks) {
        hideSun = 0.0F;
        hideMoon = 0.0F;
        hideSunset = 0.0F;
        voidOpacity = 1.0F;
        FOG.reset();
        VOID.reset();
        List<SkyLayer> list = layersOf(world);
        if (list == null) {
            return;
        }
        for (SkyLayer layer : list) {
            float visibility = layer.update(world, list, partialTicks);
            if (visibility <= 0.0F) {
                continue;
            }
            if (layer.hideSun) {
                hideSun = Math.max(hideSun, visibility);
            }
            if (layer.hideMoon) {
                hideMoon = Math.max(hideMoon, visibility);
            }
            if (layer.hideSunset) {
                hideSunset = Math.max(hideSunset, visibility);
            }
            FOG.mix(layer.fogColor, visibility);
            VOID.mix(layer.voidColor, visibility);
            voidOpacity *= 1.0F - visibility * (1.0F - layer.voidOpacity);
        }
    }

    /**
     * Draws the sky layers. Called from {@code RenderGlobal.renderSky} after the sky color and
     * sunrise are drawn and before the sun, with the camera at the origin and the quarter turn
     * around the y axis that vanilla applies for the sun.
     */
    public static void render(World world, float partialTicks) {
        List<SkyLayer> list = layersOf(world);
        if (list == null) {
            return;
        }
        for (SkyLayer layer : list) {
            layer.render(world, partialTicks);
        }
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F - world.getRainStrength(partialTicks));
    }

    // ---------------------------------------------------------------- changes to the vanilla sky

    /** Sets the color for the vanilla sun or moon, which are blended by alpha. */
    public static void colorCelestial(World world, float partialTicks, boolean isSun) {
        float hidden = isSun ? hideSun : hideMoon;
        GlStateManager.color(1.0F, 1.0F, 1.0F, (1.0F - world.getRainStrength(partialTicks)) * (1.0F - hidden));
    }

    /** @return the sunrise/sunset color {@code {r, g, b, strength}}, weakened by the layers that hide it */
    @Nullable
    public static float[] sunset(@Nullable float[] color) {
        if (color == null || hideSunset <= 0.0F) {
            return color;
        }
        if (hideSunset >= 1.0F) {
            return null;
        }
        return new float[]{color[0], color[1], color[2], color[3] * (1.0F - hideSunset)};
    }

    public static boolean isVoidHidden() {
        return voidOpacity < 1.0E-3F;
    }

    public static boolean isVoidChanged() {
        return voidOpacity < 1.0F || VOID.isSet();
    }

    /** Sets color and blending for the plane that vanilla draws below the horizon. */
    public static void colorVoid(World world, Vec3d sky) {
        boolean tinted = world.provider.isSkyColored();
        float red = (float) sky.x * (tinted ? 0.2F : 1.0F) + (tinted ? 0.04F : 0.0F);
        float green = (float) sky.y * (tinted ? 0.2F : 1.0F) + (tinted ? 0.04F : 0.0F);
        float blue = (float) sky.z * (tinted ? 0.6F : 1.0F) + (tinted ? 0.1F : 0.0F);
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(VOID.red(red), VOID.green(green), VOID.blue(blue), voidOpacity);
    }

    /** @return the tint of the fog, or {@code null} if no visible layer sets one */
    @Nullable
    public static Tint fog() {
        return FOG.isSet() ? FOG : null;
    }

    /** Colors of several layers on top of a base color that is only known later. */
    public static final class Tint {
        private float red;
        private float green;
        private float blue;
        private float base = 1.0F;

        void reset() {
            red = green = blue = 0.0F;
            base = 1.0F;
        }

        void mix(int color, float strength) {
            if (color < 0) {
                return;
            }
            float keep = 1.0F - strength;
            red = red * keep + (color >> 16 & 255) / 255.0F * strength;
            green = green * keep + (color >> 8 & 255) / 255.0F * strength;
            blue = blue * keep + (color & 255) / 255.0F * strength;
            base *= keep;
        }

        boolean isSet() {
            return base < 1.0F;
        }

        public float red(float value) {
            return value * base + red;
        }

        public float green(float value) {
            return value * base + green;
        }

        public float blue(float value) {
            return value * base + blue;
        }
    }
}
