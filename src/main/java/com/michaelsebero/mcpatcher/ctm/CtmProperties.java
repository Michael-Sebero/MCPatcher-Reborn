package com.michaelsebero.mcpatcher.ctm;

import com.michaelsebero.mcpatcher.block.SpriteHooks;
import com.michaelsebero.mcpatcher.util.BiomeMatcher;
import com.michaelsebero.mcpatcher.util.BlockMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/** One {@code optifine/ctm/**.properties} file. */
final class CtmProperties {

    enum Connect {
        BLOCK, TILE, STATE, MATERIAL
    }

    /** Special tile entries. */
    static final String SKIP = "<skip>";
    static final String DEFAULT = "<default>";

    final ResourceLocation file;
    final String name;
    final CtmMethod method;
    /** Sprite names of the {@code matchTiles}, or {@code null}. */
    final List<String> matchTileNames;
    final List<BlockMatcher> matchBlocks;
    final List<String> tileNames;
    final Set<EnumFacing> faces;
    final Connect connect;
    final BiomeMatcher biomes;
    final RangeList heights;
    final int[] weights;
    final int totalWeight;
    final int randomLoops;
    final int symmetry;
    final boolean linked;
    final boolean innerSeams;
    final int width;
    final int height;
    final int tintIndex;
    final List<BlockMatcher> connectBlocks;
    final List<String> connectTileNames;

    // Resolved after stitching.
    TextureAtlasSprite[] tiles;
    TextureAtlasSprite[] connectTiles;

    private CtmProperties(ResourceLocation file, Properties p, CtmMethod method, List<String> matchTileNames,
                          List<BlockMatcher> matchBlocks, List<String> tileNames) {
        this.file = file;
        this.name = Resources.baseName(file.getPath());
        this.method = method;
        this.matchTileNames = matchTileNames;
        this.matchBlocks = matchBlocks;
        this.tileNames = tileNames;
        this.faces = parseFaces(p.getProperty("faces"));
        String connectValue = p.getProperty("connect");
        Connect c = matchBlocks != null && matchTileNames == null ? Connect.BLOCK : Connect.TILE;
        if (connectValue != null) {
            try {
                c = Connect.valueOf(connectValue.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                MCPLog.warn("{}: unknown connect type '{}'", file, connectValue);
            }
        }
        this.connect = c;
        this.biomes = BiomeMatcher.parse(p.getProperty("biomes"));
        RangeList h = RangeList.parse(p.getProperty("heights"));
        if (h == null && (p.getProperty("minHeight") != null || p.getProperty("maxHeight") != null)) {
            h = RangeList.of(Parse.integer(p.getProperty("minHeight"), Integer.MIN_VALUE),
                    Parse.integer(p.getProperty("maxHeight"), Integer.MAX_VALUE));
        }
        this.heights = h;
        int[] w = Parse.intList(p.getProperty("weights"));
        int total = 0;
        if (w != null) {
            int[] cumulative = new int[w.length];
            for (int i = 0; i < w.length; i++) {
                total += Math.max(0, w[i]);
                cumulative[i] = total;
            }
            w = total > 0 ? cumulative : null;
        }
        this.weights = w;
        this.totalWeight = Math.max(1, total);
        this.randomLoops = Math.max(0, Math.min(9, Parse.integer(p.getProperty("randomLoops"), 0)));
        String sym = p.getProperty("symmetry", "none").trim().toLowerCase(Locale.ROOT);
        this.symmetry = sym.equals("opposite") ? 2 : sym.equals("all") ? 6 : 1;
        this.linked = Parse.bool(p.getProperty("linked"), false);
        this.innerSeams = Parse.bool(p.getProperty("innerSeams"), false);
        this.width = Math.max(1, Parse.integer(p.getProperty("width"), 1));
        this.height = Math.max(1, Parse.integer(p.getProperty("height"), 1));
        this.tintIndex = Parse.integer(p.getProperty("tintIndex"), -1);
        String connectBlocksValue = p.getProperty("connectBlocks");
        this.connectBlocks = connectBlocksValue == null ? null : BlockMatcher.parseList(connectBlocksValue);
        String connectTilesValue = p.getProperty("connectTiles");
        this.connectTileNames = connectTilesValue == null ? null : spriteNames(connectTilesValue);
        if (p.getProperty("tintBlock") != null) {
            MCPLog.warn("{}: tintBlock is not supported; the overlay uses tintIndex of the block itself", file);
        }
    }

    @Nullable
    static CtmProperties parse(ResourceLocation file, Properties p) {
        String fileName = Resources.baseName(file.getPath());
        CtmMethod method = CtmMethod.byName(p.getProperty("method", "ctm"));
        if (method == null) {
            MCPLog.warn("{}: unknown method '{}'", file, p.getProperty("method"));
            return null;
        }
        List<String> matchTiles = p.getProperty("matchTiles") == null ? null : spriteNames(p.getProperty("matchTiles"));
        List<BlockMatcher> matchBlocks = null;
        String blocks = p.getProperty("matchBlocks");
        if (blocks != null) {
            matchBlocks = BlockMatcher.parseList(blocks);
            String metadata = p.getProperty("metadata");
            if (metadata != null) {
                List<BlockMatcher> withMeta = new ArrayList<>();
                for (BlockMatcher matcher : matchBlocks) {
                    BlockMatcher m = BlockMatcher.parse(matcher.getBlock().getRegistryName() + ":" + metadata.trim().replace(' ', ','));
                    withMeta.add(m != null ? m : matcher);
                }
                matchBlocks = withMeta;
            }
        }
        if (matchTiles == null && matchBlocks == null) {
            // Implicit match from the file name: block_<name>.properties or <tile>.properties.
            if (fileName.startsWith("block_")) {
                matchBlocks = BlockMatcher.parseList(fileName.substring(6));
            } else {
                matchTiles = spriteNames(fileName);
            }
        }
        if ((matchBlocks != null && matchBlocks.isEmpty()) && matchTiles == null) {
            MCPLog.warn("{}: no valid blocks to match", file);
            return null;
        }
        String tilesValue = p.getProperty("tiles");
        if (tilesValue == null) {
            MCPLog.warn("{}: no tiles", file);
            return null;
        }
        List<String> tiles = parseTiles(tilesValue, file);
        if (tiles.size() < method.tiles) {
            MCPLog.warn("{}: method {} needs at least {} tiles, found {}", file, method.id, method.tiles, tiles.size());
            return null;
        }
        CtmProperties properties = new CtmProperties(file, p, method, matchTiles, matchBlocks, tiles);
        if (method == CtmMethod.REPEAT || method == CtmMethod.OVERLAY_REPEAT) {
            if (tiles.size() < properties.width * properties.height) {
                MCPLog.warn("{}: repeat {}x{} needs {} tiles", file, properties.width, properties.height,
                        properties.width * properties.height);
                return null;
            }
        }
        return properties;
    }

    /** Names in {@code matchTiles}: {@code stone} means {@code minecraft:blocks/stone}. */
    static List<String> spriteNames(String value) {
        List<String> out = new ArrayList<>();
        for (String token : Parse.tokens(value)) {
            String name = token;
            String namespace = "minecraft";
            int colon = name.indexOf(':');
            if (colon > 0) {
                namespace = name.substring(0, colon);
                name = name.substring(colon + 1);
            }
            if (name.endsWith(".png")) {
                name = name.substring(0, name.length() - 4);
            }
            if (name.startsWith("textures/")) {
                name = name.substring(9);
            } else if (name.indexOf('/') < 0) {
                name = "blocks/" + name;
            }
            out.add(namespace + ":" + name);
        }
        return out;
    }

    /** Tile entries become sprite file locations (or the special markers). */
    private static List<String> parseTiles(String value, ResourceLocation file) {
        List<String> out = new ArrayList<>();
        for (String token : Parse.tokens(value)) {
            if (token.equals(SKIP) || token.equals(DEFAULT)) {
                out.add(token);
                continue;
            }
            if (token.matches("[0-9]+-[0-9]+")) {
                String[] bounds = token.split("-");
                int from = Integer.parseInt(bounds[0]);
                int to = Integer.parseInt(bounds[1]);
                for (int i = from; i <= to; i++) {
                    out.add(Resources.resolve(Integer.toString(i), file, ".png").toString());
                }
                continue;
            }
            String path = token;
            if (path.indexOf(':') < 0 && path.indexOf('/') > 0 && !path.startsWith("textures/")
                    && !path.startsWith("optifine/") && !path.startsWith("mcpatcher/")
                    && !path.startsWith("./") && !path.startsWith("~/")) {
                path = "textures/" + path;
            }
            out.add(Resources.resolve(path, file, ".png").toString());
        }
        return out;
    }

    private static Set<EnumFacing> parseFaces(@Nullable String value) {
        if (value == null) {
            return EnumSet.allOf(EnumFacing.class);
        }
        Set<EnumFacing> faces = EnumSet.noneOf(EnumFacing.class);
        for (String token : Parse.tokens(value.toLowerCase(Locale.ROOT))) {
            switch (token) {
                case "bottom":
                    faces.add(EnumFacing.DOWN);
                    break;
                case "top":
                    faces.add(EnumFacing.UP);
                    break;
                case "north":
                    faces.add(EnumFacing.NORTH);
                    break;
                case "south":
                    faces.add(EnumFacing.SOUTH);
                    break;
                case "east":
                    faces.add(EnumFacing.EAST);
                    break;
                case "west":
                    faces.add(EnumFacing.WEST);
                    break;
                case "sides":
                    faces.addAll(EnumSet.of(EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.EAST, EnumFacing.WEST));
                    break;
                case "all":
                    faces.addAll(EnumSet.allOf(EnumFacing.class));
                    break;
                default:
                    MCPLog.warn("Unknown face '{}'", token);
            }
        }
        return faces;
    }

    /** Registers every tile with the block atlas. */
    void registerSprites() {
        for (String tile : tileNames) {
            if (!tile.equals(SKIP) && !tile.equals(DEFAULT)) {
                SpriteHooks.request(new ResourceLocation(tile));
            }
        }
    }

    /** @return {@code false} if a tile is missing from the atlas */
    boolean resolve(TextureMap map) {
        tiles = new TextureAtlasSprite[tileNames.size()];
        for (int i = 0; i < tiles.length; i++) {
            String tile = tileNames.get(i);
            if (tile.equals(SKIP) || tile.equals(DEFAULT)) {
                tiles[i] = null;
                continue;
            }
            TextureAtlasSprite sprite = SpriteHooks.lookup(map, new ResourceLocation(tile));
            if (sprite == null) {
                MCPLog.warn("{}: tile not found: {}", file, tile);
                return false;
            }
            tiles[i] = sprite;
        }
        if (connectTileNames != null) {
            List<TextureAtlasSprite> list = new ArrayList<>();
            for (String name : connectTileNames) {
                TextureAtlasSprite sprite = map.getTextureExtry(name);
                if (sprite != null) {
                    list.add(sprite);
                }
            }
            connectTiles = list.toArray(new TextureAtlasSprite[0]);
        }
        return true;
    }

    boolean isSkip(int tile) {
        return tile < tileNames.size() && tileNames.get(tile).equals(SKIP);
    }

    boolean isDefault(int tile) {
        return tile < tileNames.size() && tileNames.get(tile).equals(DEFAULT);
    }
}
