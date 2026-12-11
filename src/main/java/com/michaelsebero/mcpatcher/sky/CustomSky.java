package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Custom Sky: layered sky boxes per dimension ({@code optifine/sky/world<N>/sky<M>.properties})
 * and sun/moon texture replacements ({@code optifine/sky/world0/sun.png}, {@code moon_phases.png}).
 */
public final class CustomSky {

    private static final String[] DIRS = {"optifine/sky/", "mcpatcher/sky/"};
    private static final ResourceLocation SUN = new ResourceLocation("textures/environment/sun.png");
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");

    private static volatile Map<Integer, List<SkyLayer>> layers = Collections.emptyMap();
    private static volatile Map<ResourceLocation, ResourceLocation> textures = Collections.emptyMap();

    private CustomSky() {
    }

    public static void reload() {
        layers = Collections.emptyMap();
        textures = Collections.emptyMap();
        if (!MCPConfig.customSky) {
            return;
        }
        Map<Integer, List<SkyLayer>> found = new HashMap<>();
        for (int dim = -1; dim <= 1; dim++) {
            List<SkyLayer> list = new ArrayList<>();
            for (String dir : DIRS) {
                String world = dir + "world" + dim + "/sky";
                int misses = 0;
                for (int i = 1; i < 1000 && misses < 10; i++) {
                    ResourceLocation file = new ResourceLocation(world + i + ".properties");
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
                if (!list.isEmpty()) {
                    break;
                }
            }
            if (!list.isEmpty()) {
                found.put(dim, list);
                MCPLog.debug("Custom sky: {} layers for dimension {}", list.size(), dim);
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

    public static boolean hasTextureOverrides() {
        return !textures.isEmpty();
    }

    public static ResourceLocation redirect(ResourceLocation location) {
        ResourceLocation replacement = textures.get(location);
        return replacement != null ? replacement : location;
    }

    public static boolean hasLayers(World world) {
        return layers.containsKey(world.provider.getDimension());
    }

    /**
     * Draws the sky layers. Called from {@code RenderGlobal.renderSky} after the sky color and
     * sunrise are drawn and before the sun, with the model-view matrix centered on the camera.
     */
    public static void render(World world, float partialTicks) {
        List<SkyLayer> list = layers.get(world.provider.getDimension());
        if (list == null) {
            return;
        }
        int timeOfDay = (int) (world.getWorldTime() % 24000L);
        float celestialAngle = world.getCelestialAngle(partialTicks);
        float rain = world.getRainStrength(partialTicks);
        float thunder = world.getThunderStrength(partialTicks);
        if (rain > 0.0F) {
            thunder /= rain;
        }
        for (SkyLayer layer : list) {
            if (layer.isActive(world, timeOfDay)) {
                layer.render(world, timeOfDay, celestialAngle, rain, thunder);
            }
        }
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F - rain);
    }
}
