package com.michaelsebero.mcpatcher.gui;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;

/**
 * Custom main-menu panorama. {@code optifine/gui/background<N>/panorama_0..5.png} are
 * alternatives to the vanilla panorama, picked at random by {@code weight} each time the title
 * screen opens. {@code background.properties} (in {@code optifine/gui/} for the vanilla set, or
 * in the alternative's folder) sets {@code weight}, the blur passes {@code blur1} (64),
 * {@code blur2} (3) and {@code blur3} (3), and the overlay gradients {@code overlay1.top},
 * {@code overlay1.bottom}, {@code overlay2.top}, {@code overlay2.bottom} (ARGB hex).
 */
public final class CustomPanorama {

    private static final FieldRef PATHS = new FieldRef(GuiMainMenu.class, "TITLE_PANORAMA_PATHS", "field_73978_o");
    private static final String VANILLA = "textures/gui/title/background";
    private static final Random RANDOM = new Random();

    /** One panorama set. */
    public static final class Panorama {
        final ResourceLocation[] faces = new ResourceLocation[6];
        final int weight;
        public final int blur1;
        public final int blur2;
        public final int blur3;
        public final int overlay1Top;
        public final int overlay1Bottom;
        public final int overlay2Top;
        public final int overlay2Bottom;

        Panorama(String folder, @Nullable Properties p) {
            for (int i = 0; i < 6; i++) {
                faces[i] = new ResourceLocation(folder + "/panorama_" + i + ".png");
            }
            weight = Math.max(1, Parse.integer(p == null ? null : p.getProperty("weight"), 1));
            blur1 = Math.max(1, Parse.integer(p == null ? null : p.getProperty("blur1"), 64));
            blur2 = Math.max(1, Parse.integer(p == null ? null : p.getProperty("blur2"), 3));
            blur3 = Math.max(0, Parse.integer(p == null ? null : p.getProperty("blur3"), 3));
            overlay1Top = argb(p, "overlay1.top", 0x80FFFFFF);
            overlay1Bottom = argb(p, "overlay1.bottom", 0x00FFFFFF);
            overlay2Top = argb(p, "overlay2.top", 0);
            overlay2Bottom = argb(p, "overlay2.bottom", 0x80000000);
        }

        private static int argb(@Nullable Properties p, String key, int fallback) {
            String value = p == null ? null : p.getProperty(key);
            if (value == null) {
                return fallback;
            }
            String v = value.trim();
            if (v.startsWith("#")) {
                v = v.substring(1);
            } else if (v.startsWith("0x")) {
                v = v.substring(2);
            }
            try {
                long parsed = Long.parseLong(v, 16);
                return v.length() <= 6 ? (int) parsed | 0xFF000000 : (int) parsed;
            } catch (NumberFormatException e) {
                MCPLog.warn("Panorama: invalid color {}={}", key, value);
                return fallback;
            }
        }
    }

    private static volatile List<Panorama> panoramas = new ArrayList<>();
    @Nullable
    private static volatile Panorama current;
    @Nullable
    private static ResourceLocation[] vanillaPaths;

    private CustomPanorama() {
    }

    public static void reload() {
        restore();
        current = null;
        List<Panorama> list = new ArrayList<>();
        if (MCPConfig.customPanorama) {
            Properties vanillaProps = Resources.properties(new ResourceLocation("optifine/gui/background.properties"));
            List<Panorama> alternatives = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                String folder = "optifine/gui/background" + i;
                if (Resources.exists(new ResourceLocation(folder + "/panorama_0.png"))) {
                    Properties p = Resources.properties(new ResourceLocation(folder + "/background.properties"));
                    alternatives.add(new Panorama(folder, p != null ? p : vanillaProps));
                }
            }
            if (vanillaProps != null || !alternatives.isEmpty()) {
                list.add(new Panorama(VANILLA, vanillaProps));
                list.addAll(alternatives);
            }
        }
        panoramas = list;
    }

    /** Picks a panorama for a newly opened title screen. */
    public static void onTitleScreen() {
        List<Panorama> list = panoramas;
        if (list.isEmpty()) {
            current = null;
            return;
        }
        int total = 0;
        for (Panorama p : list) {
            total += p.weight;
        }
        int roll = RANDOM.nextInt(total);
        Panorama chosen = list.get(0);
        for (Panorama p : list) {
            roll -= p.weight;
            if (roll < 0) {
                chosen = p;
                break;
            }
        }
        current = chosen;
        ResourceLocation[] paths = paths();
        if (paths != null) {
            System.arraycopy(chosen.faces, 0, paths, 0, Math.min(paths.length, 6));
        }
    }

    @Nullable
    public static Panorama current() {
        return current;
    }

    @Nullable
    private static ResourceLocation[] paths() {
        Object value = PATHS.get(null);
        if (!(value instanceof ResourceLocation[])) {
            return null;
        }
        ResourceLocation[] paths = (ResourceLocation[]) value;
        if (vanillaPaths == null) {
            vanillaPaths = paths.clone();
        }
        return paths;
    }

    private static void restore() {
        if (vanillaPaths != null) {
            ResourceLocation[] paths = paths();
            if (paths != null) {
                System.arraycopy(vanillaPaths, 0, paths, 0, paths.length);
            }
        }
    }
}
