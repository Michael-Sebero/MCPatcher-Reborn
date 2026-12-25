package com.michaelsebero.mcpatcher.util;

import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;

/**
 * A set of biomes named in a properties file. Names may be registry names ({@code plains},
 * {@code minecraft:ice_flats}) or legacy display names ({@code Ice Plains}, {@code IcePlains});
 * a leading {@code !} inverts the whole list.
 */
public final class BiomeMatcher {

    private final Set<Biome> biomes;
    private final boolean inverted;

    private BiomeMatcher(Set<Biome> biomes, boolean inverted) {
        this.biomes = biomes;
        this.inverted = inverted;
    }

    @Nullable
    public static BiomeMatcher parse(@Nullable String value) {
        String[] tokens = Parse.tokens(value);
        if (tokens.length == 0) {
            return null;
        }
        boolean inverted = false;
        Set<Biome> set = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String token : tokens) {
            String name = token;
            if (name.startsWith("!")) {
                inverted = true;
                name = name.substring(1);
            }
            if (name.isEmpty()) {
                continue;
            }
            int before = set.size();
            find(name, set);
            if (set.size() == before) {
                MCPLog.warn("Unknown biome '{}'", name);
            }
        }
        return new BiomeMatcher(set, inverted);
    }

    private static void find(String name, Set<Biome> out) {
        String simple = simplify(name);
        boolean namespaced = name.indexOf(':') > 0;
        for (Biome biome : Biome.REGISTRY) {
            if (biome == null) {
                continue;
            }
            ResourceLocation id = biome.getRegistryName();
            if (id != null) {
                if (namespaced ? id.toString().equalsIgnoreCase(name) : id.getPath().equalsIgnoreCase(name)) {
                    out.add(biome);
                    continue;
                }
            }
            if (simplify(biome.getBiomeName()).equals(simple)) {
                out.add(biome);
            }
        }
    }

    private static String simplify(String name) {
        return name.replace(" ", "").replace("_", "").toLowerCase(Locale.ROOT);
    }

    /** @return whether the list names the biome, no matter if the list is inverted */
    public boolean names(@Nullable Biome biome) {
        return biome != null && biomes.contains(biome);
    }

    public boolean matches(@Nullable Biome biome) {
        boolean contained = biome != null && biomes.contains(biome);
        return inverted != contained;
    }
}
