package com.michaelsebero.mcpatcher.font;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Custom (HD) fonts: {@code optifine/font/ascii.png} (or {@code mcpatcher/font/...}) replaces
 * {@code textures/font/ascii.png}, at any resolution; the same works for
 * {@code ascii_sga.png} and the {@code unicode_page_XX.png} pages. A {@code .properties} file
 * next to the font image can set {@code width.<char code>=<pixels>} to override glyph widths.
 */
public final class CustomFonts {

    private static final String[] DIRS = {"optifine/", "mcpatcher/"};
    private static final FieldRef LOCATION = new FieldRef(FontRenderer.class, "locationFontTexture", "field_111273_g");
    private static final FieldRef CHAR_WIDTH = new FieldRef(FontRenderer.class, "charWidth", "field_78286_d");
    private static final FieldRef UNICODE_PAGES = new FieldRef(FontRenderer.class, "UNICODE_PAGE_LOCATIONS", "field_111274_c");

    private static final Map<FontRenderer, ResourceLocation> ORIGINAL = new IdentityHashMap<>();

    private CustomFonts() {
    }

    public static void reload() {
        Minecraft mc = Minecraft.getMinecraft();
        apply(mc.fontRenderer);
        apply(mc.standardGalacticFontRenderer);
        reloadUnicodePages();
    }

    private static void apply(@Nullable FontRenderer font) {
        if (font == null) {
            return;
        }
        Object current = LOCATION.get(font);
        if (!(current instanceof ResourceLocation)) {
            return;
        }
        ResourceLocation original = ORIGINAL.computeIfAbsent(font, f -> (ResourceLocation) current);
        ResourceLocation custom = MCPConfig.customFonts ? custom(original) : null;
        ResourceLocation wanted = custom != null ? custom : original;
        if (!wanted.equals(current)) {
            LOCATION.set(font, wanted);
            font.onResourceManagerReload(Resources.manager());
            MCPLog.debug("Font {} uses {}", original, wanted);
        }
        if (custom != null) {
            applyWidths(font, custom);
        }
    }

    /** {@code textures/font/x.png} → {@code optifine/font/x.png} when a resource pack has it. */
    @Nullable
    private static ResourceLocation custom(ResourceLocation original) {
        String path = original.getPath();
        if (!path.startsWith("textures/")) {
            return null;
        }
        String rest = path.substring("textures/".length());
        for (String dir : DIRS) {
            ResourceLocation candidate = new ResourceLocation(original.getNamespace(), dir + rest);
            if (Resources.exists(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static void applyWidths(FontRenderer font, ResourceLocation texture) {
        String path = texture.getPath();
        ResourceLocation propertiesFile = new ResourceLocation(texture.getNamespace(),
                path.substring(0, path.length() - ".png".length()) + ".properties");
        Properties p = Resources.properties(propertiesFile);
        Object widths = CHAR_WIDTH.get(font);
        if (p == null || !(widths instanceof int[])) {
            return;
        }
        int[] charWidth = (int[]) widths;
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("width.")) {
                continue;
            }
            int index = Parse.integer(key.substring("width.".length()), -1);
            float width = Parse.decimal(p.getProperty(key), -1.0F);
            if (index >= 0 && index < charWidth.length && width >= 0.0F) {
                charWidth[index] = Math.round(width);
            }
        }
    }

    private static void reloadUnicodePages() {
        Object value = UNICODE_PAGES.get(null);
        if (!(value instanceof ResourceLocation[])) {
            return;
        }
        ResourceLocation[] pages = (ResourceLocation[]) value;
        for (int page = 0; page < pages.length; page++) {
            ResourceLocation vanilla = new ResourceLocation(String.format("textures/font/unicode_page_%02x.png", page));
            ResourceLocation custom = MCPConfig.customFonts ? custom(vanilla) : null;
            // vanilla fills missing entries lazily
            pages[page] = custom;
        }
    }
}
