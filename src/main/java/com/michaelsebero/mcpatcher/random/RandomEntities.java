package com.michaelsebero.mcpatcher.random;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Random entity and block-entity textures. For a texture {@code textures/X.png} the variants live
 * in the first of these directories that has any:
 * <ol>
 *     <li>{@code optifine/random/X} (mirrors {@code textures/});</li>
 *     <li>{@code optifine/mob/...} and {@code mcpatcher/mob/...} (mirror {@code textures/entity/}).</li>
 * </ol>
 * A {@code .properties} file next to the variants selects them by rules; without one, all
 * numbered variants ({@code X2.png}, {@code X3.png}, ...) are used uniformly. Variant 1 is always
 * the original texture.
 */
public final class RandomEntities {

    private static final String[] DEPENDENT_SUFFIXES = {
            "_armor", "_eyes", "_exploding", "_shooting", "_fur", "_invulnerable", "_angry", "_tame", "_collar"
    };

    private static final Entry NONE = new Entry(null, null, null);
    private static final Map<ResourceLocation, Entry> CACHE = new HashMap<>();
    private static final Map<ResourceLocation, Boolean> EXISTS = new HashMap<>();

    private RandomEntities() {
    }

    public static void reload() {
        CACHE.clear();
        EXISTS.clear();
    }

    /** @return the texture to use for {@code texture} when rendering {@code subject} */
    public static ResourceLocation redirect(ResourceLocation texture, Subject subject) {
        if (!MCPConfig.randomEntities) {
            return texture;
        }
        Entry entry = entry(texture);
        if (entry == NONE) {
            return texture;
        }
        int variant = entry.select(subject);
        return variantLocation(texture, entry.randomBase, variant);
    }

    /**
     * @return the variant number chosen for {@code texture} and {@code subject} (1 = original), so
     *         that models and sounds can follow the texture
     */
    public static int variantOf(ResourceLocation texture, Subject subject) {
        Entry entry = entry(texture);
        return entry == NONE ? 1 : entry.select(subject);
    }

    private static Entry entry(ResourceLocation texture) {
        Entry entry = CACHE.get(texture);
        if (entry == null) {
            entry = build(texture);
            CACHE.put(texture, entry);
        }
        return entry;
    }

    private static ResourceLocation variantLocation(ResourceLocation texture, ResourceLocation base, int variant) {
        if (variant <= 1) {
            return texture;
        }
        ResourceLocation location = Resources.withIndex(base, variant);
        if (!exists(location)) {
            MCPLog.warnOnce("random-missing:" + location, "Random texture not found: " + location);
            return texture;
        }
        return location;
    }

    private static boolean exists(ResourceLocation location) {
        Boolean known = EXISTS.get(location);
        if (known == null) {
            known = Resources.exists(location);
            EXISTS.put(location, known);
        }
        return known;
    }

    private static Entry build(ResourceLocation texture) {
        String path = texture.getPath();
        if (!path.startsWith("textures/") || !path.endsWith(".png") || path.startsWith("textures/atlas/")) {
            return NONE;
        }
        for (ResourceLocation base : randomLocations(texture)) {
            Entry entry = buildAt(texture, base);
            if (entry != null) {
                MCPLog.debug("Random textures for {} from {}", texture, base);
                return entry;
            }
        }
        return NONE;
    }

    /** The candidate random-variant base paths of a texture, in priority order. */
    static List<ResourceLocation> randomLocations(ResourceLocation texture) {
        List<ResourceLocation> out = new ArrayList<>(3);
        String namespace = texture.getNamespace();
        String path = texture.getPath();
        out.add(new ResourceLocation(namespace, "optifine/random/" + path.substring("textures/".length())));
        if (path.startsWith("textures/entity/")) {
            String rest = path.substring("textures/entity/".length());
            out.add(new ResourceLocation(namespace, "optifine/mob/" + rest));
            out.add(new ResourceLocation(namespace, "mcpatcher/mob/" + rest));
        }
        return out;
    }

    @Nullable
    private static Entry buildAt(ResourceLocation texture, ResourceLocation base) {
        String basePath = base.getPath().substring(0, base.getPath().length() - 4);
        ResourceLocation propertiesFile = new ResourceLocation(base.getNamespace(), basePath + ".properties");
        Properties properties = Resources.properties(propertiesFile);
        if (properties == null) {
            String parent = parentPath(basePath);
            if (parent != null) {
                propertiesFile = new ResourceLocation(base.getNamespace(), parent + ".properties");
                properties = Resources.properties(propertiesFile);
            }
        }
        if (properties != null) {
            RandomProperties rules = RandomProperties.parse(properties, RandomProperties.TEXTURE_KEYS,
                    propertiesFile.toString());
            if (rules != null) {
                return new Entry(base, rules, null);
            }
        }
        List<ResourceLocation> variants = new ArrayList<>();
        variants.add(texture);
        for (int index = 2, misses = 0; misses < 10; index++) {
            ResourceLocation candidate = Resources.withIndex(base, index);
            if (exists(candidate)) {
                variants.add(candidate);
                misses = 0;
            } else {
                misses++;
            }
        }
        if (variants.size() <= 1) {
            return null;
        }
        return new Entry(base, null, variants);
    }

    @Nullable
    private static String parentPath(String path) {
        for (String suffix : DEPENDENT_SUFFIXES) {
            if (path.endsWith(suffix)) {
                return path.substring(0, path.length() - suffix.length());
            }
        }
        return null;
    }

    private static final class Entry {
        final ResourceLocation randomBase;
        final RandomProperties rules;
        final List<ResourceLocation> autoVariants;

        Entry(ResourceLocation randomBase, RandomProperties rules, List<ResourceLocation> autoVariants) {
            this.randomBase = randomBase;
            this.rules = rules;
            this.autoVariants = autoVariants;
        }

        int select(Subject subject) {
            if (rules != null) {
                return rules.select(subject);
            }
            if (autoVariants != null) {
                int i = subject.randomId() % autoVariants.size();
                // Variant numbers follow the file numbers: index 0 is the original (1).
                return i == 0 ? 1 : variantNumber(autoVariants.get(i));
            }
            return 1;
        }

        private int variantNumber(ResourceLocation location) {
            String path = location.getPath();
            int end = path.length() - 4;
            int start = end;
            while (start > 0 && Character.isDigit(path.charAt(start - 1))) {
                start--;
            }
            try {
                return Integer.parseInt(path.substring(start, end));
            } catch (NumberFormatException e) {
                return 1;
            }
        }
    }
}
