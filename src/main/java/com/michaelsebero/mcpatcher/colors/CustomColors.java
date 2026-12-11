package com.michaelsebero.mcpatcher.colors;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.util.BlockMatcher;
import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockNewLeaf;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockStem;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeSwamp;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Custom Colors: biome colormaps ({@code optifine/colormap/}), custom block colormaps, sky, fog and
 * underwater colors, light maps ({@code optifine/lightmap/}) and the fixed colors of
 * {@code optifine/color.properties}.
 * <p>
 * Every lookup returns {@link #NONE} when no resource pack customizes it; callers then use the
 * vanilla value.
 */
public final class CustomColors {

    public static final int NONE = -1;

    private static final String[] COLORMAP_DIRS = {"optifine/colormap/", "mcpatcher/colormap/"};
    private static final String[] LIGHTMAP_DIRS = {"optifine/lightmap/", "mcpatcher/lightmap/"};
    private static final String[] COLOR_PROPERTIES = {"optifine/color.properties", "mcpatcher/color.properties"};

    private static final FieldRef COLOR_CODE = new FieldRef(FontRenderer.class, "colorCode", "field_78285_g");
    private static final FieldRef LIQUID_COLOR = new FieldRef(Potion.class, "liquidColor", "field_76414_N");
    private static final FieldRef MAP_COLOR_VALUE = new FieldRef(MapColor.class, "colorValue", "field_76291_p");
    private static final FieldRef DYE_TO_RGB = new FieldRef(EntitySheep.class, "DYE_TO_RGB", "field_175514_bm");

    private static final String[] MAP_COLOR_NAMES = {
            "air", "grass", "sand", "cloth", "tnt", "ice", "iron", "foliage", "snow", "clay", "dirt", "stone",
            "water", "wood", "quartz", "adobe", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "silver", "cyan", "purple", "blue", "brown", "green", "red", "black", "gold", "diamond", "lapis",
            "emerald", "podzol", "netherrack"};

    private static volatile Colormaps maps = Colormaps.EMPTY;
    private static volatile Map<Integer, LightMap> lightMaps = Collections.emptyMap();

    private static int fogNether = NONE;
    private static int fogEnd = NONE;
    private static int lilyPad = NONE;

    private static final Backups BACKUPS = new Backups();

    private CustomColors() {
    }

    // ---------------------------------------------------------------- loading

    private static final class Colormaps {
        static final Colormaps EMPTY = new Colormaps();

        Colormap grass;
        Colormap foliage;
        Colormap water;
        Colormap swampGrass;
        Colormap swampFoliage;
        Colormap pine;
        Colormap birch;
        Colormap sky;
        Colormap fog;
        Colormap underwater;
        Colormap redstone;
        Colormap pumpkinStem;
        Colormap melonStem;
        final Map<Block, List<Colormap>> blocks = new IdentityHashMap<>();

        boolean isEmpty() {
            return grass == null && foliage == null && water == null && swampGrass == null
                    && swampFoliage == null && pine == null && birch == null && sky == null && fog == null
                    && underwater == null && redstone == null && pumpkinStem == null && melonStem == null
                    && blocks.isEmpty();
        }
    }

    public static void reload() {
        BACKUPS.restore();
        maps = Colormaps.EMPTY;
        lightMaps = Collections.emptyMap();
        fogNether = NONE;
        fogEnd = NONE;
        lilyPad = NONE;
        if (!MCPConfig.customColors) {
            return;
        }
        Properties colors = null;
        ResourceLocation colorsFile = null;
        for (String path : COLOR_PROPERTIES) {
            ResourceLocation candidate = new ResourceLocation(path);
            colors = Resources.properties(candidate);
            if (colors != null) {
                colorsFile = candidate;
                break;
            }
        }
        Colormap.Format defaultFormat = Colormap.Format.VANILLA;
        if (colors != null) {
            String f = colors.getProperty("palette.format");
            if ("grid".equalsIgnoreCase(f)) {
                defaultFormat = Colormap.Format.GRID;
            } else if ("fixed".equalsIgnoreCase(f)) {
                defaultFormat = Colormap.Format.FIXED;
            }
        }

        Colormaps m = new Colormaps();
        m.grass = colormap("grass", Colormap.Format.VANILLA);
        m.foliage = colormap("foliage", Colormap.Format.VANILLA);
        m.water = colormap("water", Colormap.Format.VANILLA);
        m.swampGrass = colormap("swampgrass", Colormap.Format.VANILLA);
        m.swampFoliage = colormap("swampfoliage", Colormap.Format.VANILLA);
        m.pine = colormap("pine", Colormap.Format.VANILLA);
        m.birch = colormap("birch", Colormap.Format.VANILLA);
        m.sky = colormap("sky0", Colormap.Format.VANILLA);
        m.fog = colormap("fog0", Colormap.Format.VANILLA);
        m.underwater = colormap("underwater", Colormap.Format.VANILLA);
        m.redstone = colormap("redstone", Colormap.Format.VANILLA);
        Colormap stem = colormap("stem", Colormap.Format.VANILLA);
        m.pumpkinStem = first(colormap("pumpkinstem", Colormap.Format.VANILLA), stem);
        m.melonStem = first(colormap("melonstem", Colormap.Format.VANILLA), stem);
        loadBlockColormaps(m, defaultFormat, colors, colorsFile);
        if (!m.isEmpty()) {
            maps = m;
        }

        Map<Integer, LightMap> lm = new HashMap<>();
        for (int dim = -1; dim <= 1; dim++) {
            for (String dir : LIGHTMAP_DIRS) {
                LightMap map = LightMap.load(new ResourceLocation(dir + "world" + dim + ".png"));
                if (map != null) {
                    lm.put(dim, map);
                    break;
                }
            }
        }
        lightMaps = lm;

        if (colors != null) {
            applyColorProperties(colors);
        }
        MCPLog.debug("Custom colors: {} block colormaps, {} light maps", m.blocks.size(), lm.size());
    }

    @Nullable
    private static Colormap first(@Nullable Colormap a, @Nullable Colormap b) {
        return a != null ? a : b;
    }

    @Nullable
    private static Colormap colormap(String name, Colormap.Format format) {
        for (String dir : COLORMAP_DIRS) {
            Colormap map = Colormap.load(new ResourceLocation(dir + name), format);
            if (map != null) {
                return map;
            }
        }
        return null;
    }

    private static void loadBlockColormaps(Colormaps m, Colormap.Format defaultFormat,
                                           @Nullable Properties colors, @Nullable ResourceLocation colorsFile) {
        for (String dir : COLORMAP_DIRS) {
            for (String sub : new String[]{"custom", "blocks"}) {
                for (ResourceLocation file : Resources.list(dir + sub, ".properties")) {
                    String path = file.getPath();
                    ResourceLocation base = new ResourceLocation(file.getNamespace(),
                            path.substring(0, path.length() - ".properties".length()));
                    Properties p = Resources.properties(file);
                    Colormap map = Colormap.load(base, p, defaultFormat);
                    if (map == null) {
                        continue;
                    }
                    List<BlockMatcher> blocks = map.blocks;
                    if (blocks.isEmpty()) {
                        blocks = BlockMatcher.parseList(Resources.baseName(path));
                    }
                    register(m, map, blocks);
                }
            }
        }
        if (colors == null) {
            return;
        }
        String prefix = "palette.block.";
        for (String key : colors.stringPropertyNames()) {
            if (!key.startsWith(prefix)) {
                continue;
            }
            String image = key.substring(prefix.length());
            ResourceLocation imageFile = Resources.resolve(image, colorsFile, ".png");
            String imagePath = imageFile.getPath();
            ResourceLocation base = new ResourceLocation(imageFile.getNamespace(),
                    imagePath.endsWith(".png") ? imagePath.substring(0, imagePath.length() - 4) : imagePath);
            Colormap map = Colormap.load(base, defaultFormat);
            if (map != null) {
                register(m, map, BlockMatcher.parseList(colors.getProperty(key)));
            }
        }
    }

    private static void register(Colormaps m, Colormap map, List<BlockMatcher> blocks) {
        Colormap bound = map.withBlocks(blocks);
        for (BlockMatcher matcher : blocks) {
            Block block = matcher.getBlock();
            if (block != null) {
                List<Colormap> list = m.blocks.computeIfAbsent(block, b -> new ArrayList<>());
                if (!list.contains(bound)) {
                    list.add(bound);
                }
            }
        }
    }

    // ---------------------------------------------------------------- biome colors

    public static int grassColor(IBlockAccess world, BlockPos pos) {
        Colormaps m = maps;
        if (m.grass == null && m.swampGrass == null) {
            return NONE;
        }
        return blend(world, pos, m.grass, m.swampGrass, true);
    }

    public static int foliageColor(IBlockAccess world, BlockPos pos) {
        Colormaps m = maps;
        if (m.foliage == null && m.swampFoliage == null) {
            return NONE;
        }
        return blend(world, pos, m.foliage, m.swampFoliage, false);
    }

    public static int waterColor(IBlockAccess world, BlockPos pos) {
        Colormap map = maps.water;
        return map == null ? NONE : map.blended(world, pos);
    }

    /**
     * Averages the 3x3 biome samples around {@code pos}; swamp biomes use {@code swamp} when the pack
     * has it. A sample without a colormap uses the biome's own vanilla color.
     */
    private static int blend(IBlockAccess world, BlockPos pos, @Nullable Colormap normal, @Nullable Colormap swamp,
                             boolean grass) {
        int r = 0;
        int g = 0;
        int b = 0;
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                sample.setPos(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
                Biome biome = world.getBiome(sample);
                Colormap map = biome instanceof BiomeSwamp && swamp != null ? swamp : normal;
                int c;
                if (map != null) {
                    c = map.color(biome, sample);
                } else {
                    c = grass ? biome.getGrassColorAtPos(sample) : biome.getFoliageColorAtPos(sample);
                }
                r += c >> 16 & 255;
                g += c >> 8 & 255;
                b += c & 255;
            }
        }
        return (r / 9) << 16 | (g / 9) << 8 | (b / 9);
    }

    // ---------------------------------------------------------------- block colors

    /**
     * Custom color for a block, or {@link #NONE}. Called from {@code BlockColors.colorMultiplier}.
     */
    public static int blockColor(IBlockState state, @Nullable IBlockAccess world, @Nullable BlockPos pos, int tintIndex) {
        Colormaps m = maps;
        Block block = state.getBlock();
        if (block == Blocks.REDSTONE_WIRE && m.redstone != null) {
            return m.redstone.indexed(state.getValue(BlockRedstoneWire.POWER));
        }
        if (block == Blocks.PUMPKIN_STEM && m.pumpkinStem != null) {
            return m.pumpkinStem.indexed(state.getValue(BlockStem.AGE));
        }
        if (block == Blocks.MELON_STEM && m.melonStem != null) {
            return m.melonStem.indexed(state.getValue(BlockStem.AGE));
        }
        if (block == Blocks.WATERLILY && lilyPad != NONE && world != null && pos != null) {
            return lilyPad;
        }
        if (block instanceof BlockLeaves && (m.pine != null || m.birch != null)) {
            BlockPlanks.EnumType type = leafType(state);
            Colormap map = type == BlockPlanks.EnumType.SPRUCE ? m.pine : type == BlockPlanks.EnumType.BIRCH ? m.birch : null;
            if (map != null) {
                return world != null && pos != null ? map.blended(world, pos) : map.color(null, BlockPos.ORIGIN);
            }
        }
        List<Colormap> custom = m.blocks.get(block);
        if (custom != null && world != null && pos != null) {
            for (Colormap map : custom) {
                if (BlockMatcher.any(map.blocks, state)) {
                    return map.blended(world, pos);
                }
            }
        }
        return NONE;
    }

    @Nullable
    private static BlockPlanks.EnumType leafType(IBlockState state) {
        if (state.getBlock() instanceof BlockOldLeaf) {
            return state.getValue(BlockOldLeaf.VARIANT);
        }
        if (state.getBlock() instanceof BlockNewLeaf) {
            return state.getValue(BlockNewLeaf.VARIANT);
        }
        return null;
    }

    // ---------------------------------------------------------------- sky and fog

    /** Replaces Forge's sky blend color (the biome sky color before the time-of-day factors). */
    public static int skyColor(World world, BlockPos pos) {
        Colormap map = maps.sky;
        if (map == null || world.provider.getDimension() != 0) {
            return NONE;
        }
        return map.blended(world, pos);
    }

    /** The overworld fog color for the camera position, with vanilla's daylight factors applied. */
    @Nullable
    public static Vec3d fogColor(World world, float celestialAngle) {
        Colormap map = maps.fog;
        if (map == null || world.provider.getDimension() != 0) {
            return null;
        }
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (viewer == null) {
            return null;
        }
        int c = map.blended(world, new BlockPos(viewer));
        float f = MathHelper.cos(celestialAngle * ((float) Math.PI * 2F)) * 2.0F + 0.5F;
        f = MathHelper.clamp(f, 0.0F, 1.0F);
        float r = (c >> 16 & 255) / 255.0F * (f * 0.94F + 0.06F);
        float g = (c >> 8 & 255) / 255.0F * (f * 0.94F + 0.06F);
        float b = (c & 255) / 255.0F * (f * 0.91F + 0.09F);
        return new Vec3d(r, g, b);
    }

    /**
     * Fog color replacement used from {@code EntityViewRenderEvent.FogColors}: underwater, nether
     * and end. {@code scale} carries vanilla's brightness adjustments over to the custom color.
     *
     * @return {@code {r, g, b}} or {@code null}
     */
    @Nullable
    public static float[] eventFogColor(World world, Entity viewer, boolean underwater, float r, float g, float b) {
        int color = NONE;
        float reference;
        if (underwater) {
            Colormap map = maps.underwater;
            if (map != null) {
                color = map.blended(world, new BlockPos(viewer));
            }
            reference = 0.2F; // vanilla water fog blue
            if (color == NONE) {
                return null;
            }
            float scale = MathHelper.clamp(b / reference, 0.0F, 1.0F);
            return scaled(color, scale);
        }
        int dim = world.provider.getDimension();
        if (dim == -1 && fogNether != NONE) {
            float scale = MathHelper.clamp(r / 0.2F, 0.0F, 1.5F);
            return scaled(fogNether, scale);
        }
        if (dim == 1 && fogEnd != NONE) {
            float scale = MathHelper.clamp(Math.max(r, Math.max(g, b)) / 0.627451F, 0.0F, 1.5F);
            return scaled(fogEnd, scale);
        }
        return null;
    }

    private static float[] scaled(int color, float scale) {
        return new float[]{
                Math.min(1.0F, (color >> 16 & 255) / 255.0F * scale),
                Math.min(1.0F, (color >> 8 & 255) / 255.0F * scale),
                Math.min(1.0F, (color & 255) / 255.0F * scale)};
    }

    // ---------------------------------------------------------------- light map

    public static boolean hasLightMap(World world) {
        return lightMaps.containsKey(world.provider.getDimension());
    }

    /**
     * Rewrites the 256 light-map colors.
     *
     * @return true when the colors were replaced
     */
    public static boolean updateLightMap(World world, int[] colors, float torchFlicker, float gamma, float nightVision) {
        LightMap map = lightMaps.get(world.provider.getDimension());
        if (map == null) {
            return false;
        }
        float sun;
        if (world.getLastLightningBolt() > 0) {
            sun = 1.0F;
        } else {
            sun = MathHelper.clamp((world.getSunBrightness(1.0F) - 0.2F) * 1.1666666F, 0.0F, 1.0F);
        }
        float torch = MathHelper.clamp(torchFlicker + 0.5F, 0.0F, 1.0F);
        map.fill(colors, sun, torch, gamma, nightVision);
        return true;
    }

    // ---------------------------------------------------------------- color.properties

    private static void applyColorProperties(Properties p) {
        fogNether = Parse.color(p.getProperty("fog.nether"), NONE);
        fogEnd = Parse.color(p.getProperty("fog.end"), NONE);
        lilyPad = Parse.color(p.getProperty("lilypad"), NONE);
        Map<EnumDyeColor, Integer> collar = new EnumMap<>(EnumDyeColor.class);
        Map<EnumDyeColor, Integer> sheep = new EnumMap<>(EnumDyeColor.class);
        for (String key : p.stringPropertyNames()) {
            String value = p.getProperty(key);
            try {
                if (key.startsWith("text.code.")) {
                    textCode(Integer.parseInt(key.substring("text.code.".length())), Parse.color(value, NONE));
                } else if (key.startsWith("potion.")) {
                    potion(key.substring("potion.".length()), Parse.color(value, NONE));
                } else if (key.startsWith("collar.")) {
                    dye(collar, key.substring("collar.".length()), value);
                } else if (key.startsWith("sheep.")) {
                    dye(sheep, key.substring("sheep.".length()), value);
                } else if (key.startsWith("dye.")) {
                    dye(collar, key.substring("dye.".length()), value);
                } else if (key.startsWith("map.")) {
                    mapColor(key.substring("map.".length()), Parse.color(value, NONE));
                } else if (key.startsWith("egg.shell.")) {
                    egg(key.substring("egg.shell.".length()), Parse.color(value, NONE), true);
                } else if (key.startsWith("egg.spots.")) {
                    egg(key.substring("egg.spots.".length()), Parse.color(value, NONE), false);
                }
            } catch (RuntimeException e) {
                MCPLog.warn("color.properties: invalid entry {}={} ({})", key, value, e.toString());
            }
        }
        for (Map.Entry<EnumDyeColor, Integer> e : collar.entrySet()) {
            BACKUPS.setFloats(e.getKey().getColorComponentValues(), e.getValue());
        }
        if (!sheep.isEmpty()) {
            Object map = DYE_TO_RGB.get(null);
            if (map instanceof Map) {
                for (Map.Entry<EnumDyeColor, Integer> e : sheep.entrySet()) {
                    Object rgb = ((Map<?, ?>) map).get(e.getKey());
                    if (rgb instanceof float[]) {
                        BACKUPS.setFloats((float[]) rgb, e.getValue());
                    }
                }
            }
        }
    }

    private static void textCode(int index, int color) {
        if (index < 0 || index > 15 || color == NONE) {
            return;
        }
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        if (font == null) {
            return;
        }
        Object codes = COLOR_CODE.get(font);
        if (codes instanceof int[]) {
            int[] array = (int[]) codes;
            BACKUPS.setInt(array, index, color);
            int shadow = (color & 0xFCFCFC) >> 2;
            BACKUPS.setInt(array, index + 16, shadow);
        }
    }

    private static void potion(String name, int color) {
        if (color == NONE) {
            return;
        }
        Potion match = null;
        String key = "effect." + name;
        for (Potion potion : Potion.REGISTRY) {
            ResourceLocation id = Potion.REGISTRY.getNameForObject(potion);
            if (potion.getName().equals(key) || id != null
                    && (id.toString().equals(name) || id.getPath().equals(name.toLowerCase(Locale.ROOT)))) {
                match = potion;
                break;
            }
        }
        if (match == null) {
            MCPLog.debug("color.properties: unknown potion {}", name);
            return;
        }
        BACKUPS.setField(LIQUID_COLOR, match, color);
    }

    private static void dye(Map<EnumDyeColor, Integer> out, String name, String value) {
        EnumDyeColor dye = Parse.dyeColor(name);
        int color = Parse.color(value, NONE);
        if (dye != null && color != NONE) {
            out.put(dye, color);
        }
    }

    private static void mapColor(String name, int color) {
        if (color == NONE) {
            return;
        }
        String n = name.toLowerCase(Locale.ROOT);
        int index = -1;
        if (n.equals("white")) {
            n = "snow";
        } else if (n.equals("orange")) {
            n = "adobe";
        }
        for (int i = 0; i < MAP_COLOR_NAMES.length; i++) {
            if (MAP_COLOR_NAMES[i].equals(n)) {
                index = i;
                break;
            }
        }
        if (index < 0 && n.endsWith("_terracotta")) {
            EnumDyeColor dye = Parse.dyeColor(n.substring(0, n.length() - "_terracotta".length()));
            if (dye != null) {
                index = 36 + dye.getMetadata();
            }
        }
        if (index < 0 || MapColor.COLORS[index] == null) {
            MCPLog.debug("color.properties: unknown map color {}", name);
            return;
        }
        BACKUPS.setField(MAP_COLOR_VALUE, MapColor.COLORS[index], color);
    }

    private static void egg(String name, int color, boolean shell) {
        if (color == NONE) {
            return;
        }
        ResourceLocation id = null;
        for (ResourceLocation key : EntityList.ENTITY_EGGS.keySet()) {
            String translation = EntityList.getTranslationName(key);
            if (key.toString().equals(name) || key.getPath().equalsIgnoreCase(name)
                    || name.equalsIgnoreCase(translation)) {
                id = key;
                break;
            }
        }
        if (id == null) {
            MCPLog.debug("color.properties: no spawn egg for {}", name);
            return;
        }
        EntityList.EntityEggInfo old = EntityList.ENTITY_EGGS.get(id);
        BACKUPS.rememberEgg(id, old);
        EntityList.ENTITY_EGGS.put(id, new EntityList.EntityEggInfo(id,
                shell ? color : old.primaryColor, shell ? old.secondaryColor : color));
    }

    /** Vanilla values changed by color.properties, restored before each reload. */
    private static final class Backups {
        private final List<Runnable> undo = new ArrayList<>();
        private final Map<ResourceLocation, EntityList.EntityEggInfo> eggs = new HashMap<>();

        void setInt(int[] array, int index, int value) {
            int old = array[index];
            undo.add(() -> array[index] = old);
            array[index] = value;
        }

        void setFloats(float[] rgb, int color) {
            float[] old = rgb.clone();
            undo.add(() -> System.arraycopy(old, 0, rgb, 0, old.length));
            rgb[0] = (color >> 16 & 255) / 255.0F;
            rgb[1] = (color >> 8 & 255) / 255.0F;
            rgb[2] = (color & 255) / 255.0F;
        }

        void setField(FieldRef field, Object target, int value) {
            Object old = field.get(target);
            if (old == null) {
                return;
            }
            if (field.set(target, value)) {
                undo.add(() -> field.set(target, old));
            }
        }

        void rememberEgg(ResourceLocation id, EntityList.EntityEggInfo info) {
            eggs.putIfAbsent(id, info);
        }

        void restore() {
            for (int i = undo.size() - 1; i >= 0; i--) {
                try {
                    undo.get(i).run();
                } catch (RuntimeException e) {
                    MCPLog.warn("Could not restore a vanilla color: {}", e.toString());
                }
            }
            undo.clear();
            EntityList.ENTITY_EGGS.putAll(eggs);
            eggs.clear();
        }
    }
}
