package com.michaelsebero.mcpatcher.gui;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Custom loading screens ({@code optifine/gui/loading/background<dim>.png}): the background of
 * the "Downloading terrain" screen depends on the dimension being entered.
 * {@code optifine/gui/loading/loading.properties} sets {@code scaleMode} (fixed, full, stretch),
 * {@code scale} and {@code center}, globally or per dimension as {@code dim<N>.<key>}.
 */
public final class LoadingScreens {

    private enum ScaleMode {
        FIXED, FULL, STRETCH
    }

    private static final class Screen {
        final ResourceLocation texture;
        final ScaleMode mode;
        final int scale;
        final boolean center;

        Screen(ResourceLocation texture, ScaleMode mode, int scale, boolean center) {
            this.texture = texture;
            this.mode = mode;
            this.scale = scale;
            this.center = center;
        }
    }

    private static volatile Map<Integer, Screen> screens = Collections.emptyMap();
    private LoadingScreens() {
    }

    public static void reload() {
        screens = Collections.emptyMap();
        if (!MCPConfig.customLoadingScreens) {
            return;
        }
        Properties p = Resources.properties(new ResourceLocation("optifine/gui/loading/loading.properties"));
        Map<Integer, Screen> map = new HashMap<>();
        for (ResourceLocation file : Resources.list("optifine/gui/loading", ".png")) {
            if (!"minecraft".equals(file.getNamespace())) {
                continue;
            }
            String name = Resources.baseName(file.getPath());
            if (!name.startsWith("background")) {
                continue;
            }
            int dim;
            try {
                dim = Integer.parseInt(name.substring("background".length()));
            } catch (NumberFormatException e) {
                continue;
            }
            String modeName = property(p, dim, "scaleMode");
            ScaleMode mode = ScaleMode.FIXED;
            if (modeName != null) {
                try {
                    mode = ScaleMode.valueOf(modeName.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) {
                    // keep FIXED
                }
            }
            int scale = Math.max(1, Parse.integer(property(p, dim, "scale"), mode == ScaleMode.FIXED ? 2 : 1));
            boolean center = Parse.bool(property(p, dim, "center"), false);
            map.put(dim, new Screen(file, mode, scale, center));
        }
        screens = map;
    }

    @Nullable
    private static String property(@Nullable Properties p, int dim, String key) {
        if (p == null) {
            return null;
        }
        String value = p.getProperty("dim" + dim + "." + key);
        return value != null ? value : p.getProperty(key);
    }

    /**
     * Draws the custom background for the dimension being loaded.
     *
     * @return true when it was drawn (the vanilla dirt background is then skipped)
     */
    public static boolean drawBackground(int width, int height) {
        Map<Integer, Screen> map = screens;
        if (map.isEmpty()) {
            return false;
        }
        // the client switches to the new world before it shows the terrain screen
        Minecraft mc = Minecraft.getMinecraft();
        int dim = mc.world != null ? mc.world.provider.getDimension() : mc.player != null ? mc.player.dimension : 0;
        Screen screen = map.get(dim);
        if (screen == null) {
            return false;
        }
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        Minecraft.getMinecraft().getTextureManager().bindTexture(screen.texture);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        double tile = 16.0 * screen.scale;
        double u = width / tile;
        double v = height / tile;
        double u0 = 0.0;
        double v0 = 0.0;
        if (screen.center) {
            u0 = (tile - width) / (tile * 2.0);
            v0 = (tile - height) / (tile * 2.0);
        }
        if (screen.mode == ScaleMode.FULL) {
            double size = Math.max(width, height);
            u = screen.scale * width / size;
            v = screen.scale * height / size;
            if (screen.center) {
                u0 = screen.scale * (size - width) / (size * 2.0);
                v0 = screen.scale * (size - height) / (size * 2.0);
            }
        } else if (screen.mode == ScaleMode.STRETCH) {
            u = screen.scale;
            v = screen.scale;
            u0 = 0.0;
            v0 = 0.0;
        }
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        buffer.pos(0.0, height, 0.0).tex(u0, v0 + v).color(255, 255, 255, 255).endVertex();
        buffer.pos(width, height, 0.0).tex(u0 + u, v0 + v).color(255, 255, 255, 255).endVertex();
        buffer.pos(width, 0.0, 0.0).tex(u0 + u, v0).color(255, 255, 255, 255).endVertex();
        buffer.pos(0.0, 0.0, 0.0).tex(u0, v0).color(255, 255, 255, 255).endVertex();
        tessellator.draw();
        return true;
    }
}
