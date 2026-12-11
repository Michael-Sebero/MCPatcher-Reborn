package com.michaelsebero.mcpatcher.block;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.block.QuadUtil;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDirt;
import net.minecraft.block.BlockGrass;
import net.minecraft.block.BlockMycelium;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Properties;

/**
 * Better grass: the sides of grass, mycelium and podzol (and their snowy forms) show the top
 * texture, either everywhere (fast) or only where the slope continues (fancy). Textures and which
 * blocks take part can be set in {@code optifine/bettergrass.properties}.
 */
public final class BetterGrass {

    private static final ResourceLocation CONFIG = new ResourceLocation("optifine/bettergrass.properties");

    private static boolean grass = true;
    private static boolean snow = true;
    private static boolean mycelium = true;
    private static boolean podzol = true;
    private static String grassTop = "minecraft:blocks/grass_top";
    private static String snowTop = "minecraft:blocks/snow";
    private static String myceliumTop = "minecraft:blocks/mycelium_top";
    private static String podzolTop = "minecraft:blocks/dirt_podzol_top";

    private static volatile TextureAtlasSprite grassSprite;
    private static volatile TextureAtlasSprite snowSprite;
    private static volatile TextureAtlasSprite myceliumSprite;
    private static volatile TextureAtlasSprite podzolSprite;

    private BetterGrass() {
    }

    public static boolean isEnabled() {
        return MCPConfig.betterGrass != MCPConfig.BetterGrassMode.OFF && grassSprite != null;
    }

    public static void load() {
        grass = snow = mycelium = podzol = true;
        grassTop = "minecraft:blocks/grass_top";
        snowTop = "minecraft:blocks/snow";
        myceliumTop = "minecraft:blocks/mycelium_top";
        podzolTop = "minecraft:blocks/dirt_podzol_top";
        Properties p = Resources.properties(CONFIG);
        if (p != null) {
            grass = Parse.bool(p.getProperty("grass"), true);
            snow = Parse.bool(p.getProperty("grass.snow"), true);
            mycelium = Parse.bool(p.getProperty("mycelium"), true);
            podzol = Parse.bool(p.getProperty("podzol"), true);
            grassTop = spriteName(p.getProperty("texture.grass"), grassTop);
            snowTop = spriteName(p.getProperty("texture.snow"), snowTop);
            myceliumTop = spriteName(p.getProperty("texture.mycelium"), myceliumTop);
            podzolTop = spriteName(p.getProperty("texture.podzol"), podzolTop);
        }
        for (String name : new String[]{grassTop, snowTop, myceliumTop, podzolTop}) {
            SpriteHooks.requestSprite(name);
        }
    }

    private static String spriteName(@Nullable String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        String v = value.trim();
        String namespace = "minecraft";
        int colon = v.indexOf(':');
        if (colon > 0) {
            namespace = v.substring(0, colon);
            v = v.substring(colon + 1);
        }
        if (v.startsWith("textures/")) {
            v = v.substring(9);
        }
        if (v.endsWith(".png")) {
            v = v.substring(0, v.length() - 4);
        }
        return namespace + ":" + v;
    }

    public static void resolve(TextureMap map) {
        grassSprite = map.getTextureExtry(grassTop);
        snowSprite = map.getTextureExtry(snowTop);
        myceliumSprite = map.getTextureExtry(myceliumTop);
        podzolSprite = map.getTextureExtry(podzolTop);
    }

    public static boolean affects(IBlockState state) {
        Block block = state.getBlock();
        return block instanceof BlockGrass || block instanceof BlockMycelium || block == Blocks.DIRT;
    }

    /**
     * Rewrites the side quads of one face.
     *
     * @return {@code null} to keep the quads, else the replacement list
     */
    @Nullable
    public static List<BakedQuad> apply(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face,
                                        List<BakedQuad> quads) {
        if (face == null || face.getAxis() == EnumFacing.Axis.Y || quads.isEmpty()) {
            return null;
        }
        Block block = state.getBlock();
        boolean snowy = isSnowy(world, pos);
        TextureAtlasSprite top;
        boolean tinted;
        if (snowy) {
            if (!snow) {
                return null;
            }
            top = snowSprite;
            tinted = false;
        } else if (block instanceof BlockGrass) {
            if (!grass) {
                return null;
            }
            top = grassSprite;
            tinted = true;
        } else if (block instanceof BlockMycelium) {
            if (!mycelium) {
                return null;
            }
            top = myceliumSprite;
            tinted = false;
        } else if (block == Blocks.DIRT && state.getValue(BlockDirt.VARIANT) == BlockDirt.DirtType.PODZOL) {
            if (!podzol) {
                return null;
            }
            top = podzolSprite;
            tinted = false;
        } else {
            return null;
        }
        if (top == null) {
            return null;
        }
        if (MCPConfig.betterGrass == MCPConfig.BetterGrassMode.FANCY) {
            BlockPos below = pos.offset(face).down();
            IBlockState neighbor = world.getBlockState(below);
            boolean continues = snowy ? isSnowy(world, below) || neighbor.getBlock() == block
                    : neighbor.getBlock() == block;
            if (!continues) {
                return null;
            }
        }
        // Keep the first quad's geometry (the base side), drop the overlay quad.
        BakedQuad base = null;
        for (BakedQuad quad : quads) {
            if (quad.getFace() == face && QuadUtil.isFullFace(quad)) {
                base = quad;
                break;
            }
        }
        if (base == null) {
            return null;
        }
        return java.util.Collections.singletonList(QuadUtil.retexture(base, top, tinted ? 0 : -1));
    }

    private static boolean isSnowy(IBlockAccess world, BlockPos pos) {
        Block above = world.getBlockState(pos.up()).getBlock();
        return above == Blocks.SNOW_LAYER || above == Blocks.SNOW;
    }
}
