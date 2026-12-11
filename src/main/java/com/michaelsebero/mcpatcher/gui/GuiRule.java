package com.michaelsebero.mcpatcher.gui;

import com.michaelsebero.mcpatcher.random.Villagers;
import com.michaelsebero.mcpatcher.util.BiomeMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.Resources;
import com.michaelsebero.mcpatcher.util.StringMatcher;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** One {@code optifine/gui/container/*.properties} file. */
final class GuiRule {

    enum Container {
        ANVIL("anvil"), BEACON("beacon"), BREWING_STAND("brewing_stand"), CHEST("generic_54"),
        CRAFTING("crafting_table"), DISPENSER("dispenser"), ENCHANTMENT("enchanting_table"), FURNACE("furnace"),
        HOPPER("hopper"), HORSE("horse"), VILLAGER("villager"), SHULKER_BOX("shulker_box"), CREATIVE(null),
        INVENTORY("inventory");

        @Nullable
        final ResourceLocation texture;

        Container(@Nullable String texture) {
            this.texture = texture == null ? null : new ResourceLocation("textures/gui/container/" + texture + ".png");
        }
    }

    final ResourceLocation file;
    final Container container;
    final Map<ResourceLocation, ResourceLocation> textures;
    @Nullable
    final StringMatcher name;
    @Nullable
    final BiomeMatcher biomes;
    @Nullable
    final RangeList heights;
    @Nullable
    final Boolean large;
    @Nullable
    final Boolean trapped;
    @Nullable
    final Boolean christmas;
    @Nullable
    final Boolean ender;
    @Nullable
    final RangeList levels;
    @Nullable
    final int[][] professions;
    @Nullable
    final Set<String> variants;
    @Nullable
    final Set<EnumDyeColor> colors;

    private GuiRule(ResourceLocation file, Container container, Map<ResourceLocation, ResourceLocation> textures,
                    Properties p) {
        this.file = file;
        this.container = container;
        this.textures = textures;
        this.name = p.getProperty("name") == null ? null : StringMatcher.parse(p.getProperty("name"));
        this.biomes = p.getProperty("biomes") == null ? null : BiomeMatcher.parse(p.getProperty("biomes"));
        this.heights = p.getProperty("heights") == null ? null : RangeList.parse(p.getProperty("heights"));
        this.large = bool(p, "large");
        this.trapped = bool(p, "trapped");
        this.christmas = bool(p, "christmas");
        this.ender = bool(p, "ender");
        this.levels = p.getProperty("levels") == null ? null : RangeList.parse(p.getProperty("levels"));
        this.professions = Villagers.parse(p.getProperty("professions"));
        String v = p.getProperty("variants");
        if (v == null) {
            this.variants = null;
        } else {
            Set<String> set = new java.util.HashSet<>();
            for (String token : Parse.tokens(v)) {
                set.add(token.toLowerCase(Locale.ROOT));
            }
            this.variants = set;
        }
        this.colors = Parse.dyeColors(p.getProperty("colors"));
    }

    @Nullable
    private static Boolean bool(Properties p, String key) {
        String value = p.getProperty(key);
        return value == null ? null : Parse.bool(value, false);
    }

    @Nullable
    static GuiRule parse(ResourceLocation file, Properties p) {
        String c = p.getProperty("container");
        if (c == null) {
            MCPLog.warn("{}: container is required", file);
            return null;
        }
        Container container;
        try {
            container = Container.valueOf(c.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            MCPLog.warn("{}: unknown container '{}'", file, c);
            return null;
        }
        Map<ResourceLocation, ResourceLocation> textures = new HashMap<>();
        String main = p.getProperty("texture");
        if (main != null && container.texture != null) {
            textures.put(container.texture, Resources.resolve(main, file, ".png"));
        }
        for (String key : p.stringPropertyNames()) {
            if (!key.startsWith("texture.")) {
                continue;
            }
            String path = key.substring("texture.".length()).replace('\\', '/');
            if (path.startsWith("/")) {
                path = path.substring(1);
            }
            if (path.endsWith(".png")) {
                path = path.substring(0, path.length() - 4);
            }
            textures.put(new ResourceLocation("textures/gui/" + path + ".png"),
                    Resources.resolve(p.getProperty(key), file, ".png"));
        }
        if (textures.isEmpty()) {
            MCPLog.warn("{}: no textures", file);
            return null;
        }
        return new GuiRule(file, container, textures, p);
    }
}
