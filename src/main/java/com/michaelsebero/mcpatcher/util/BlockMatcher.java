package com.michaelsebero.mcpatcher.util;

import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One block selector of a {@code matchBlocks} / {@code blocks} list:
 * {@code stone}, {@code minecraft:stone}, {@code minecraft:stone:variant=granite,diorite},
 * {@code planks:0,2} (metadata) or a legacy numeric id.
 */
public final class BlockMatcher {

    private final Block block;
    private final Set<Integer> metadata;
    private final Map<String, Set<String>> properties;

    private BlockMatcher(Block block, Set<Integer> metadata, Map<String, Set<String>> properties) {
        this.block = block;
        this.metadata = metadata;
        this.properties = properties;
    }

    public Block getBlock() {
        return block;
    }

    /**
     * 1.13+ block names, as packs for newer versions write them, and the 1.12 selector for the
     * same block. Used only when the name is not a block here.
     */
    private static final Map<String, String> MODERN_NAMES = new HashMap<>();

    static {
        String[][] names = {
                {"grass_block", "grass"},
                {"coarse_dirt", "dirt:variant=coarse_dirt"},
                {"podzol", "dirt:variant=podzol"},
                {"dirt_path", "grass_path"},
                {"red_sand", "sand:variant=red_sand"},
                {"dandelion", "yellow_flower"},
                {"poppy", "red_flower:type=poppy"},
                {"blue_orchid", "red_flower:type=blue_orchid"},
                {"allium", "red_flower:type=allium"},
                {"azure_bluet", "red_flower:type=houstonia"},
                {"red_tulip", "red_flower:type=red_tulip"},
                {"orange_tulip", "red_flower:type=orange_tulip"},
                {"white_tulip", "red_flower:type=white_tulip"},
                {"pink_tulip", "red_flower:type=pink_tulip"},
                {"oxeye_daisy", "red_flower:type=oxeye_daisy"},
                {"sunflower", "double_plant:variant=sunflower"},
                {"lilac", "double_plant:variant=syringa"},
                {"rose_bush", "double_plant:variant=double_rose"},
                {"peony", "double_plant:variant=paeonia"},
                {"tall_grass", "double_plant:variant=double_grass"},
                {"large_fern", "double_plant:variant=double_fern"},
                {"short_grass", "tallgrass:type=tall_grass"},
                {"fern", "tallgrass:type=fern"},
                {"snow_block", "snow"},
                {"oak_leaves", "leaves:variant=oak"},
                {"spruce_leaves", "leaves:variant=spruce"},
                {"birch_leaves", "leaves:variant=birch"},
                {"jungle_leaves", "leaves:variant=jungle"},
                {"acacia_leaves", "leaves2:variant=acacia"},
                {"dark_oak_leaves", "leaves2:variant=dark_oak"},
                {"melon", "melon_block"},
                {"nether_bricks", "nether_brick"},
                {"cobweb", "web"},
        };
        for (String[] name : names) {
            MODERN_NAMES.put(name[0], name[1]);
        }
    }

    /** @return the selectors of a whitespace separated list (invalid entries are skipped with a warning) */
    public static List<BlockMatcher> parseList(@Nullable String value) {
        return parseList(value, false);
    }

    /**
     * @param quiet skip unknown blocks without a warning, for lists written for newer versions,
     *              which name blocks 1.12 does not have
     */
    public static List<BlockMatcher> parseList(@Nullable String value, boolean quiet) {
        List<BlockMatcher> out = new ArrayList<>();
        if (value == null) {
            return out;
        }
        for (String token : value.trim().split("\\s+")) {
            if (token.isEmpty()) {
                continue;
            }
            BlockMatcher matcher = parse(token);
            if (matcher == null) {
                if (!quiet) {
                    MCPLog.warn("Unknown block '{}'", token);
                }
            } else {
                out.add(matcher);
            }
        }
        return out;
    }

    @Nullable
    public static BlockMatcher parse(String token) {
        String[] parts = token.split(":");
        int index = 0;
        String name;
        if (parts.length >= 2 && !parts[1].contains("=") && !isNumberList(parts[1]) && !isNumberList(parts[0])) {
            name = parts[0] + ":" + parts[1];
            index = 2;
        } else {
            name = parts[0];
            index = 1;
        }
        Block block = lookup(name);
        if (block == null) {
            String bare = name.startsWith("minecraft:") ? name.substring("minecraft:".length()) : name;
            String modern = MODERN_NAMES.get(bare);
            return modern != null && index == parts.length ? parse(modern) : null;
        }
        Set<Integer> metadata = null;
        Map<String, Set<String>> properties = null;
        for (int i = index; i < parts.length; i++) {
            String part = parts[i];
            int eq = part.indexOf('=');
            if (eq > 0) {
                if (properties == null) {
                    properties = new HashMap<>();
                }
                properties.put(part.substring(0, eq), new HashSet<>(Arrays.asList(part.substring(eq + 1).split(","))));
            } else if (isNumberList(part)) {
                int[] values = Parse.intList(part.replace(',', ' '));
                if (values != null) {
                    if (metadata == null) {
                        metadata = new HashSet<>();
                    }
                    for (int v : values) {
                        metadata.add(v);
                    }
                }
            }
        }
        return new BlockMatcher(block, metadata, properties);
    }

    private static boolean isNumberList(String text) {
        return !text.isEmpty() && text.matches("[0-9,\\-]+");
    }

    @Nullable
    private static Block lookup(String name) {
        if (name.matches("[0-9]+")) {
            Block block = Block.getBlockById(Integer.parseInt(name));
            return block == null || (block.getRegistryName() != null && "air".equals(block.getRegistryName().getPath()) && !name.equals("0")) ? null : block;
        }
        ResourceLocation id = new ResourceLocation(name);
        return Block.REGISTRY.containsKey(id) ? Block.REGISTRY.getObject(id) : null;
    }

    public boolean matches(IBlockState state) {
        if (state.getBlock() != block) {
            return false;
        }
        if (metadata != null && !metadata.contains(block.getMetaFromState(state))) {
            return false;
        }
        if (properties != null) {
            for (Map.Entry<String, Set<String>> filter : properties.entrySet()) {
                if (!propertyMatches(state, filter.getKey(), filter.getValue())) {
                    return false;
                }
            }
        }
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean propertyMatches(IBlockState state, String name, Set<String> allowed) {
        for (IProperty property : state.getPropertyKeys()) {
            if (property.getName().equals(name)) {
                Comparable value = state.getValue(property);
                return allowed.contains(property.getName(value));
            }
        }
        return false;
    }

    /** @return {@code true} if any of the selectors matches */
    public static boolean any(List<BlockMatcher> matchers, IBlockState state) {
        for (BlockMatcher matcher : matchers) {
            if (matcher.matches(state)) {
                return true;
            }
        }
        return false;
    }
}
