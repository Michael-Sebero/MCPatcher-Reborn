package com.michaelsebero.mcpatcher.ctm;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.block.QuadUtil;
import com.michaelsebero.mcpatcher.util.BlockMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Connected textures ({@code optifine/ctm/**.properties}, also {@code mcpatcher/ctm}). Block
 * quads whose sprite or block is matched get a tile chosen from their neighbours; overlay methods
 * add extra quads on top.
 */
public final class ConnectedTextures {

    /** Face-local neighbour directions per face: left, right, down, up (texture space). */
    private static final EnumFacing[][] DIRS = {
            {EnumFacing.WEST, EnumFacing.EAST, EnumFacing.NORTH, EnumFacing.SOUTH},  // DOWN
            {EnumFacing.WEST, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.NORTH},  // UP
            {EnumFacing.EAST, EnumFacing.WEST, EnumFacing.DOWN, EnumFacing.UP},      // NORTH
            {EnumFacing.WEST, EnumFacing.EAST, EnumFacing.DOWN, EnumFacing.UP},      // SOUTH
            {EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.DOWN, EnumFacing.UP},    // WEST
            {EnumFacing.SOUTH, EnumFacing.NORTH, EnumFacing.DOWN, EnumFacing.UP},    // EAST
    };
    private static final int L = 0;
    private static final int R = 1;
    private static final int D = 2;
    private static final int U = 3;

    /** Tile of the 47-tile layout when all four edges connect, by open corners (RD, LD, RU, LU). */
    private static final int[] ALL_EDGES = {26, 45, 44, 22, 33, 23, 35, 9, 32, 34, 10, 21, 11, 8, 20, 46};

    private static final CtmProperties[] NONE = new CtmProperties[0];

    private static List<CtmProperties> loaded = Collections.emptyList();
    private static volatile Map<TextureAtlasSprite, CtmProperties[]> bySprite = Collections.emptyMap();
    private static volatile Map<Block, CtmProperties[]> byBlock = Collections.emptyMap();

    private ConnectedTextures() {
    }

    /** Parses all properties files and registers their tiles; runs before the atlas is stitched. */
    public static void load() {
        loaded = Collections.emptyList();
        bySprite = Collections.emptyMap();
        byBlock = Collections.emptyMap();
        if (!MCPConfig.connectedTextures) {
            return;
        }
        List<ResourceLocation> files = new ArrayList<>(Resources.list("optifine/ctm", ".properties"));
        files.addAll(Resources.list("mcpatcher/ctm", ".properties"));
        files.sort((a, b) -> a.toString().compareTo(b.toString()));
        List<CtmProperties> list = new ArrayList<>();
        for (ResourceLocation file : files) {
            Properties properties = Resources.properties(file);
            if (properties == null) {
                continue;
            }
            CtmProperties ctm = CtmProperties.parse(file, properties);
            if (ctm != null) {
                ctm.registerSprites();
                list.add(ctm);
            }
        }
        loaded = list;
        if (!list.isEmpty()) {
            MCPLog.info("Connected textures: {} properties files", list.size());
        }
    }

    /** Looks up the stitched sprites and builds the match tables. */
    public static void resolve(TextureMap map) {
        Map<TextureAtlasSprite, List<CtmProperties>> sprites = new IdentityHashMap<>();
        Map<Block, List<CtmProperties>> blocks = new IdentityHashMap<>();
        for (CtmProperties ctm : loaded) {
            if (!ctm.resolve(map)) {
                continue;
            }
            if (ctm.matchTileNames != null) {
                for (String name : ctm.matchTileNames) {
                    TextureAtlasSprite sprite = map.getTextureExtry(name);
                    if (sprite == null) {
                        MCPLog.debug("{}: matched tile {} is not in the atlas", ctm.file, name);
                        continue;
                    }
                    sprites.computeIfAbsent(sprite, s -> new ArrayList<>()).add(ctm);
                }
            } else if (ctm.matchBlocks != null) {
                for (BlockMatcher matcher : ctm.matchBlocks) {
                    blocks.computeIfAbsent(matcher.getBlock(), b -> new ArrayList<>()).add(ctm);
                }
            }
        }
        bySprite = freeze(sprites);
        byBlock = freeze(blocks);
    }

    private static <K> Map<K, CtmProperties[]> freeze(Map<K, List<CtmProperties>> map) {
        Map<K, CtmProperties[]> out = new IdentityHashMap<>();
        for (Map.Entry<K, List<CtmProperties>> entry : map.entrySet()) {
            out.put(entry.getKey(), entry.getValue().toArray(NONE));
        }
        return out;
    }

    public static boolean isActive() {
        return !bySprite.isEmpty() || !byBlock.isEmpty();
    }

    /** @return {@code true} if a quad with one of these sprites on this block may change */
    public static boolean affects(IBlockState state, Collection<TextureAtlasSprite> sprites) {
        if (byBlock.containsKey(state.getBlock())) {
            return true;
        }
        for (TextureAtlasSprite sprite : sprites) {
            if (bySprite.containsKey(sprite)) {
                return true;
            }
        }
        return false;
    }

    /** @return {@code true} if an overlay method may add quads to this block */
    public static boolean hasOverlays(IBlockState state, Collection<TextureAtlasSprite> sprites) {
        for (CtmProperties ctm : byBlock.getOrDefault(state.getBlock(), NONE)) {
            if (ctm.method.overlay) {
                return true;
            }
        }
        for (TextureAtlasSprite sprite : sprites) {
            for (CtmProperties ctm : bySprite.getOrDefault(sprite, NONE)) {
                if (ctm.method.overlay) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @param overlays receives the overlay quads
     * @return the quad to draw: a connected version of {@code quad}, or {@code quad} itself
     */
    public static BakedQuad apply(IBlockAccess world, IBlockState state, BlockPos pos, BakedQuad quad,
                                  List<BakedQuad> overlays) {
        EnumFacing face = quad.getFace();
        if (face == null) {
            return quad;
        }
        TextureAtlasSprite sprite = quad.getSprite();
        CtmProperties[] forSprite = bySprite.getOrDefault(sprite, NONE);
        CtmProperties[] forBlock = byBlock.getOrDefault(state.getBlock(), NONE);
        if (forSprite.length == 0 && forBlock.length == 0) {
            return quad;
        }
        IBlockState raw = world.getBlockState(pos);
        BakedQuad result = quad;
        boolean replaced = false;
        for (CtmProperties[] group : new CtmProperties[][]{forSprite, forBlock}) {
            for (CtmProperties ctm : group) {
                if (!applies(ctm, world, state, pos, face)) {
                    continue;
                }
                if (ctm.method.overlay) {
                    overlay(ctm, world, raw, pos, face, quad, overlays);
                } else if (!replaced) {
                    BakedQuad connected = connect(ctm, world, raw, pos, face, quad);
                    if (connected != null) {
                        result = connected;
                        replaced = true;
                    }
                }
            }
        }
        return result;
    }

    private static boolean applies(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                   EnumFacing face) {
        if (!ctm.faces.contains(face)) {
            return false;
        }
        if (ctm.matchBlocks != null && ctm.matchTileNames == null && !BlockMatcher.any(ctm.matchBlocks, state)) {
            return false;
        }
        if (ctm.heights != null && !ctm.heights.contains(pos.getY())) {
            return false;
        }
        return ctm.biomes == null || ctm.biomes.matches(world.getBiome(pos));
    }

    /** @return the connected quad, or {@code null} to leave the quad unchanged */
    @Nullable
    private static BakedQuad connect(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                     EnumFacing face, BakedQuad quad) {
        if (ctm.method == CtmMethod.CTM_COMPACT) {
            return null; // handled through compactQuads, see below
        }
        int tile = tile(ctm, ctm.method, world, state, pos, face, quad.getSprite());
        return tileQuad(ctm, tile, quad, quad.getTintIndex());
    }

    @Nullable
    private static BakedQuad tileQuad(CtmProperties ctm, int tile, BakedQuad quad, int tintIndex) {
        if (tile < 0 || tile >= ctm.tiles.length || ctm.isSkip(tile)) {
            return null;
        }
        TextureAtlasSprite sprite = ctm.isDefault(tile) ? quad.getSprite() : ctm.tiles[tile];
        if (sprite == null) {
            return null;
        }
        return QuadUtil.retexture(quad, sprite, tintIndex);
    }

    /**
     * {@code ctm_compact}: the face is split into quarters, each taken from one of five tiles by
     * the two edges and the corner it touches.
     *
     * @return the replacement quads, or {@code null} if the method does not apply
     */
    @Nullable
    public static List<BakedQuad> compact(IBlockAccess world, IBlockState state, BlockPos pos, BakedQuad quad) {
        EnumFacing face = quad.getFace();
        if (face == null || !QuadUtil.isFullSprite(quad)) {
            return null;
        }
        CtmProperties ctm = null;
        for (CtmProperties[] group : new CtmProperties[][]{
                bySprite.getOrDefault(quad.getSprite(), NONE), byBlock.getOrDefault(state.getBlock(), NONE)}) {
            for (CtmProperties candidate : group) {
                if (candidate.method == CtmMethod.CTM_COMPACT && applies(candidate, world, state, pos, face)) {
                    ctm = candidate;
                    break;
                }
            }
            if (ctm != null) {
                break;
            }
        }
        if (ctm == null) {
            return null;
        }
        IBlockState raw = world.getBlockState(pos);
        TextureAtlasSprite sprite = quad.getSprite();
        boolean[] edge = edges(ctm, world, raw, pos, face, sprite);
        EnumFacing[] d = DIRS[face.ordinal()];
        List<BakedQuad> out = new ArrayList<>(4);
        // Quarters: (u from, v from) = top-left (L, U), top-right (R, U), bottom-left (L, D), bottom-right (R, D).
        int[][] quarters = {{L, U}, {R, U}, {L, D}, {R, D}};
        for (int[] quarter : quarters) {
            boolean horizontal = edge[quarter[0]];
            boolean vertical = edge[quarter[1]];
            int tile;
            if (!horizontal && !vertical) {
                tile = 0;
            } else if (horizontal && !vertical) {
                tile = 2;
            } else if (!horizontal) {
                tile = 3;
            } else {
                boolean corner = isNeighbor(ctm, world, raw, pos.offset(d[quarter[0]]).offset(d[quarter[1]]), face, sprite);
                tile = corner ? 1 : 4;
            }
            TextureAtlasSprite tileSprite = ctm.isDefault(tile) || ctm.tiles[tile] == null ? sprite : ctm.tiles[tile];
            float u0 = quarter[0] == L ? 0 : 8;
            float v0 = quarter[1] == U ? 0 : 8;
            out.add(QuadUtil.subQuad(quad, u0, v0, u0 + 8, v0 + 8, tileSprite));
        }
        return out;
    }

    private static int tile(CtmProperties ctm, CtmMethod method, IBlockAccess world, IBlockState state, BlockPos pos,
                            EnumFacing face, TextureAtlasSprite sprite) {
        switch (method) {
            case CTM:
                return ctmTile(ctm, world, state, pos, face, sprite);
            case HORIZONTAL:
                return pairTile(isNeighbor(ctm, world, state, pos.offset(DIRS[face.ordinal()][L]), face, sprite),
                        isNeighbor(ctm, world, state, pos.offset(DIRS[face.ordinal()][R]), face, sprite));
            case VERTICAL:
                return pairTile(isNeighbor(ctm, world, state, pos.offset(DIRS[face.ordinal()][D]), face, sprite),
                        isNeighbor(ctm, world, state, pos.offset(DIRS[face.ordinal()][U]), face, sprite));
            case HORIZONTAL_VERTICAL: {
                int h = tile(ctm, CtmMethod.HORIZONTAL, world, state, pos, face, sprite);
                if (h != 3) {
                    return h;
                }
                return secondaryTile(tile(ctm, CtmMethod.VERTICAL, world, state, pos, face, sprite));
            }
            case VERTICAL_HORIZONTAL: {
                int v = tile(ctm, CtmMethod.VERTICAL, world, state, pos, face, sprite);
                if (v != 3) {
                    return v;
                }
                return secondaryTile(tile(ctm, CtmMethod.HORIZONTAL, world, state, pos, face, sprite));
            }
            case TOP:
                if (face.getAxis() == EnumFacing.Axis.Y) {
                    return -1;
                }
                return isNeighbor(ctm, world, state, pos.up(), face, sprite) ? 0 : -1;
            case RANDOM:
                return randomTile(ctm, world, state, pos, face);
            case REPEAT:
                return repeatTile(ctm, pos, face);
            case FIXED:
                return 0;
            default:
                return -1;
        }
    }

    /** Two-neighbour methods: both = 1, first only = 2, second only = 0, none = 3. */
    private static int pairTile(boolean first, boolean second) {
        if (first) {
            return second ? 1 : 2;
        }
        return second ? 0 : 3;
    }

    /** The second method of the combined ones uses tiles 4-6 instead of 0-2. */
    private static int secondaryTile(int tile) {
        return tile >= 0 && tile <= 2 ? tile + 4 : tile;
    }

    private static boolean[] edges(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                   EnumFacing face, TextureAtlasSprite sprite) {
        EnumFacing[] d = DIRS[face.ordinal()];
        boolean[] edge = new boolean[4];
        BlockPos front = pos.offset(face);
        for (int i = 0; i < 4; i++) {
            edge[i] = isNeighbor(ctm, world, state, pos.offset(d[i]), face, sprite);
            if (edge[i] && ctm.innerSeams) {
                edge[i] = !isNeighbor(ctm, world, state, front.offset(d[i]), face, sprite);
            }
        }
        return edge;
    }

    /** The standard 47-tile layout. */
    private static int ctmTile(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                               EnumFacing face, TextureAtlasSprite sprite) {
        boolean[] edge = edges(ctm, world, state, pos, face, sprite);
        boolean l = edge[L];
        boolean r = edge[R];
        boolean down = edge[D];
        boolean up = edge[U];
        int column = l ? (r ? 2 : 3) : (r ? 1 : 0);
        int row = down ? (up ? 2 : 1) : (up ? 3 : 0);
        int tile = row * 12 + column;
        EnumFacing[] d = DIRS[face.ordinal()];
        switch (tile) {
            case 13:
                return open(ctm, world, state, pos, d[R], d[D], face, sprite) ? 4 : 13;
            case 15:
                return open(ctm, world, state, pos, d[L], d[D], face, sprite) ? 5 : 15;
            case 37:
                return open(ctm, world, state, pos, d[R], d[U], face, sprite) ? 16 : 37;
            case 39:
                return open(ctm, world, state, pos, d[L], d[U], face, sprite) ? 17 : 39;
            case 14: {
                boolean c0 = open(ctm, world, state, pos, d[R], d[D], face, sprite);
                boolean c1 = open(ctm, world, state, pos, d[L], d[D], face, sprite);
                return c0 ? (c1 ? 7 : 29) : (c1 ? 31 : 14);
            }
            case 25: {
                boolean c0 = open(ctm, world, state, pos, d[R], d[D], face, sprite);
                boolean c2 = open(ctm, world, state, pos, d[R], d[U], face, sprite);
                return c0 ? (c2 ? 6 : 30) : (c2 ? 28 : 25);
            }
            case 27: {
                boolean c1 = open(ctm, world, state, pos, d[L], d[D], face, sprite);
                boolean c3 = open(ctm, world, state, pos, d[L], d[U], face, sprite);
                return c1 ? (c3 ? 19 : 41) : (c3 ? 43 : 27);
            }
            case 38: {
                boolean c2 = open(ctm, world, state, pos, d[R], d[U], face, sprite);
                boolean c3 = open(ctm, world, state, pos, d[L], d[U], face, sprite);
                return c3 ? (c2 ? 18 : 40) : (c2 ? 42 : 38);
            }
            case 26: {
                int mask = (open(ctm, world, state, pos, d[R], d[D], face, sprite) ? 8 : 0)
                        | (open(ctm, world, state, pos, d[L], d[D], face, sprite) ? 4 : 0)
                        | (open(ctm, world, state, pos, d[R], d[U], face, sprite) ? 2 : 0)
                        | (open(ctm, world, state, pos, d[L], d[U], face, sprite) ? 1 : 0);
                return ALL_EDGES[mask];
            }
            default:
                return tile;
        }
    }

    /** @return {@code true} if the diagonal neighbour between the two directions does not connect */
    private static boolean open(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                EnumFacing a, EnumFacing b, EnumFacing face, TextureAtlasSprite sprite) {
        return !isNeighbor(ctm, world, state, pos.offset(a).offset(b), face, sprite);
    }

    private static int randomTile(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        if (ctm.tiles.length == 1) {
            return 0;
        }
        BlockPos p = pos;
        if (ctm.linked) {
            BlockPos below = p.down();
            while (below.getY() >= 0 && world.getBlockState(below).getBlock() == state.getBlock()) {
                p = below;
                below = p.down();
            }
        }
        int group = face.ordinal() / ctm.symmetry * ctm.symmetry;
        int hash = hash(p.getX(), p.getY(), p.getZ(), group);
        for (int i = 0; i < ctm.randomLoops; i++) {
            hash = mix(hash);
        }
        hash &= Integer.MAX_VALUE;
        if (ctm.weights == null) {
            return hash % ctm.tiles.length;
        }
        int bucket = hash % ctm.totalWeight;
        for (int i = 0; i < ctm.weights.length; i++) {
            if (bucket < ctm.weights[i]) {
                return i;
            }
        }
        return ctm.weights.length - 1;
    }

    private static int repeatTile(CtmProperties ctm, BlockPos pos, EnumFacing face) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int u;
        int v;
        switch (face) {
            case DOWN:
                u = x;
                v = -z - 1;
                break;
            case UP:
                u = x;
                v = z;
                break;
            case NORTH:
                u = -x - 1;
                v = -y;
                break;
            case SOUTH:
                u = x;
                v = -y;
                break;
            case WEST:
                u = z;
                v = -y;
                break;
            default:
                u = -z - 1;
                v = -y;
                break;
        }
        u = Math.floorMod(u, ctm.width);
        v = Math.floorMod(v, ctm.height);
        return v * ctm.width + u;
    }

    static int hash(int x, int y, int z, int salt) {
        int h = x * 0x1F1F1F1F ^ y * 0x5BD1E995 ^ z * 0x27D4EB2D ^ salt * 0x165667B1;
        return mix(h);
    }

    private static int mix(int h) {
        h ^= h >>> 16;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return h;
    }

    // ------------------------------------------------------------------ neighbours

    private static boolean isNeighbor(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                      EnumFacing face, TextureAtlasSprite sprite) {
        IBlockState neighbor = world.getBlockState(pos);
        if (neighbor == state) {
            return true;
        }
        switch (ctm.connect) {
            case BLOCK:
                return neighbor.getBlock() == state.getBlock()
                        && state.getBlock().getMetaFromState(neighbor) == state.getBlock().getMetaFromState(state);
            case MATERIAL:
                return neighbor.getMaterial() != Material.AIR && neighbor.getMaterial() == state.getMaterial();
            case STATE:
                return false;
            case TILE:
            default:
                return neighbor.getMaterial() != Material.AIR && neighborSprite(world, pos, neighbor, face) == sprite;
        }
    }

    /** The sprite on the given face of the block at {@code pos}, or {@code null}. */
    @Nullable
    static TextureAtlasSprite neighborSprite(IBlockAccess world, BlockPos pos, IBlockState neighbor, EnumFacing face) {
        try {
            IBlockState actual = neighbor.getActualState(world, pos);
            IBakedModel model = Minecraft.getMinecraft().getBlockRendererDispatcher().getModelForState(actual);
            IBlockState extended = actual.getBlock().getExtendedState(actual, world, pos);
            List<BakedQuad> quads = model.getQuads(extended, face, 0L);
            if (!quads.isEmpty()) {
                return quads.get(0).getSprite();
            }
            for (BakedQuad quad : model.getQuads(extended, null, 0L)) {
                if (quad.getFace() == face) {
                    return quad.getSprite();
                }
            }
        } catch (RuntimeException ignored) {
            // models of other mods may not cope with being queried here
        }
        return null;
    }

    // ------------------------------------------------------------------ overlays

    private static void overlay(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                EnumFacing face, BakedQuad quad, List<BakedQuad> out) {
        if (!QuadUtil.isFullFace(quad)) {
            return;
        }
        if (ctm.method != CtmMethod.OVERLAY) {
            int tile = tile(ctm, ctm.method.base(), world, state, pos, face, quad.getSprite());
            BakedQuad overlay = tileQuad(ctm, tile, quad, ctm.tintIndex);
            if (overlay != null) {
                out.add(overlay);
            }
            return;
        }
        EnumFacing[] d = DIRS[face.ordinal()];
        boolean[] side = new boolean[4];
        for (int i = 0; i < 4; i++) {
            side[i] = overlayNeighbor(ctm, world, pos.offset(d[i]), face);
        }
        List<Integer> tiles = new ArrayList<>(4);
        boolean l = side[L];
        boolean r = side[R];
        boolean down = side[D];
        boolean up = side[U];
        if (l && r && down && up) {
            tiles.add(8);
        } else if (l && r && down) {
            tiles.add(5);
        } else if (l && down && up) {
            tiles.add(6);
        } else if (r && down && up) {
            tiles.add(12);
        } else if (l && r && up) {
            tiles.add(13);
        } else {
            // corners: RD, LD, RU, LU
            boolean[] corner = {
                    overlayNeighbor(ctm, world, pos.offset(d[R]).offset(d[D]), face),
                    overlayNeighbor(ctm, world, pos.offset(d[L]).offset(d[D]), face),
                    overlayNeighbor(ctm, world, pos.offset(d[R]).offset(d[U]), face),
                    overlayNeighbor(ctm, world, pos.offset(d[L]).offset(d[U]), face)};
            if (r && down) {
                tiles.add(3);
                if (corner[3]) {
                    tiles.add(16);
                }
            } else if (l && down) {
                tiles.add(4);
                if (corner[2]) {
                    tiles.add(14);
                }
            } else if (r && up) {
                tiles.add(10);
                if (corner[1]) {
                    tiles.add(2);
                }
            } else if (l && up) {
                tiles.add(11);
                if (corner[0]) {
                    tiles.add(0);
                }
            } else {
                boolean[] same = new boolean[4];
                for (int i = 0; i < 4; i++) {
                    same[i] = matchingNeighbor(ctm, world, state, pos.offset(d[i]), face, quad.getSprite());
                }
                if (l) {
                    tiles.add(9);
                }
                if (r) {
                    tiles.add(7);
                }
                if (down) {
                    tiles.add(1);
                }
                if (up) {
                    tiles.add(15);
                }
                if (corner[0] && (same[R] || same[D]) && !r && !down) {
                    tiles.add(0);
                }
                if (corner[1] && (same[L] || same[D]) && !l && !down) {
                    tiles.add(2);
                }
                if (corner[2] && (same[R] || same[U]) && !r && !up) {
                    tiles.add(14);
                }
                if (corner[3] && (same[L] || same[U]) && !l && !up) {
                    tiles.add(16);
                }
            }
        }
        for (int tile : tiles) {
            BakedQuad overlay = tileQuad(ctm, tile, quad, ctm.tintIndex);
            if (overlay != null) {
                out.add(overlay);
            }
        }
    }

    /** A neighbour that spills its overlay onto this face: a visible full block of the connect set. */
    private static boolean overlayNeighbor(CtmProperties ctm, IBlockAccess world, BlockPos pos, EnumFacing face) {
        IBlockState neighbor = world.getBlockState(pos);
        if (!neighbor.isFullCube()) {
            return false;
        }
        if (ctm.connectBlocks != null && !BlockMatcher.any(ctm.connectBlocks, neighbor)) {
            return false;
        }
        if (ctm.connectTiles != null) {
            TextureAtlasSprite sprite = neighborSprite(world, pos, neighbor, face);
            boolean found = false;
            for (TextureAtlasSprite tile : ctm.connectTiles) {
                if (tile == sprite) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        if (ctm.connectBlocks == null && ctm.connectTiles == null) {
            return false;
        }
        return !world.getBlockState(pos.offset(face)).isOpaqueCube();
    }

    /** A neighbour of the same kind as this block (it gets the overlay itself). */
    private static boolean matchingNeighbor(CtmProperties ctm, IBlockAccess world, IBlockState state, BlockPos pos,
                                            EnumFacing face, TextureAtlasSprite sprite) {
        IBlockState neighbor = world.getBlockState(pos);
        if (neighbor.getMaterial() == Material.AIR) {
            return false;
        }
        if (ctm.matchTileNames != null) {
            if (neighborSprite(world, pos, neighbor, face) != sprite) {
                return false;
            }
        } else if (ctm.matchBlocks != null && !BlockMatcher.any(ctm.matchBlocks, neighbor)) {
            return false;
        }
        return !world.getBlockState(pos.offset(face)).isOpaqueCube();
    }

    /** Sprite names in all loaded files, for diagnostics. */
    public static Map<String, Integer> summary() {
        Map<String, Integer> out = new HashMap<>();
        for (CtmProperties ctm : loaded) {
            out.merge(ctm.method.id, 1, Integer::sum);
        }
        return out;
    }
}
