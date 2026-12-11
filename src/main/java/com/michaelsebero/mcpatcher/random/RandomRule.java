package com.michaelsebero.mcpatcher.random;

import com.michaelsebero.mcpatcher.util.BiomeMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import com.michaelsebero.mcpatcher.util.StringMatcher;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityShulker;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

/**
 * One numbered rule of a random-variant properties file, e.g.
 * <pre>
 * textures.2=2-4 7
 * weights.2=10 10 10 1
 * biomes.2=desert mesa
 * heights.2=60-
 * </pre>
 * Every condition present must hold for the rule to match.
 */
public final class RandomRule {

    private final int index;
    private final int[] variants;
    private final int[] cumulativeWeights;
    private final int totalWeight;

    private final BiomeMatcher biomes;
    private final RangeList heights;
    private final StringMatcher name;
    private final int[][] professions;
    private final Set<EnumDyeColor> collarColors;
    private final Set<EnumDyeColor> colors;
    private final Boolean baby;
    private final RangeList health;
    private final boolean healthPercent;
    private final RangeList moonPhase;
    private final RangeList dayTime;
    private final Set<String> weather;
    private final RangeList sizes;
    private final java.util.List<com.michaelsebero.mcpatcher.util.BlockMatcher> blocks;
    private final java.util.List<NbtCondition> nbt;

    private RandomRule(int index, int[] variants, Properties p) {
        this.index = index;
        this.variants = variants;
        int[] weights = Parse.intList(p.getProperty("weights." + index));
        if (weights != null && weights.length > 0) {
            int[] cumulative = new int[variants.length];
            int sum = 0;
            int average = 0;
            for (int w : weights) {
                average += Math.max(0, w);
            }
            average = Math.max(1, average / weights.length);
            for (int i = 0; i < variants.length; i++) {
                sum += i < weights.length ? Math.max(0, weights[i]) : average;
                cumulative[i] = sum;
            }
            this.cumulativeWeights = sum > 0 ? cumulative : null;
            this.totalWeight = Math.max(1, sum);
        } else {
            this.cumulativeWeights = null;
            this.totalWeight = 1;
        }

        this.biomes = BiomeMatcher.parse(p.getProperty("biomes." + index));
        RangeList h = RangeList.parse(p.getProperty("heights." + index));
        if (h == null) {
            String min = p.getProperty("minHeight." + index);
            String max = p.getProperty("maxHeight." + index);
            if (min != null || max != null) {
                h = RangeList.of(Parse.integer(min, Integer.MIN_VALUE), Parse.integer(max, Integer.MAX_VALUE));
            }
        }
        this.heights = h;
        this.name = StringMatcher.parse(p.getProperty("name." + index));
        this.professions = Villagers.parse(p.getProperty("professions." + index));
        this.collarColors = Parse.dyeColors(p.getProperty("collarColors." + index));
        this.colors = Parse.dyeColors(p.getProperty("colors." + index));
        String babyValue = p.getProperty("baby." + index);
        this.baby = babyValue == null ? null : Parse.bool(babyValue, false);
        String healthValue = p.getProperty("health." + index);
        this.healthPercent = healthValue != null && healthValue.contains("%");
        this.health = RangeList.parse(healthValue == null ? null : healthValue.replace("%", ""));
        this.moonPhase = RangeList.parse(p.getProperty("moonPhase." + index));
        this.dayTime = RangeList.parse(p.getProperty("dayTime." + index));
        String weatherValue = p.getProperty("weather." + index);
        this.weather = weatherValue == null ? null : new java.util.HashSet<>(java.util.Arrays.asList(
                Parse.tokens(weatherValue.toLowerCase(Locale.ROOT))));
        this.sizes = RangeList.parse(p.getProperty("sizes." + index));
        String blockList = p.getProperty("blocks." + index);
        // newer packs name blocks 1.12 lacks; those just never match
        this.blocks = blockList == null ? null
                : com.michaelsebero.mcpatcher.util.BlockMatcher.parseList(blockList, true);
        this.nbt = NbtCondition.parseAll(p, index);
    }

    /**
     * @param listKeys the keys naming the variant list, e.g. {@code textures} and {@code skins}
     * @return the rule, or {@code null} if this index has no variant list
     */
    @Nullable
    static RandomRule parse(Properties properties, int index, String[] listKeys, String file) {
        String list = null;
        for (String key : listKeys) {
            list = properties.getProperty(key + "." + index);
            if (list != null) {
                break;
            }
        }
        if (list == null) {
            return null;
        }
        int[] variants = Parse.intList(list);
        if (variants == null || variants.length == 0) {
            MCPLog.warn("{}: rule {} has an invalid variant list '{}'", file, index, list);
            return null;
        }
        return new RandomRule(index, variants, properties);
    }

    public int getIndex() {
        return index;
    }

    public int[] getVariants() {
        return variants;
    }

    public boolean matches(Subject subject) {
        if (biomes != null && !biomes.matches(subject.spawnBiome())) {
            return false;
        }
        if (heights != null) {
            BlockPos pos = subject.spawnPos();
            if (pos == null || !heights.contains(pos.getY())) {
                return false;
            }
        }
        if (name != null && !name.matches(subject.customName())) {
            return false;
        }
        EntityLivingBase living = subject.living();
        if (professions != null && !matchesProfession(living)) {
            return false;
        }
        if (collarColors != null) {
            if (!(living instanceof EntityWolf) || !((EntityWolf) living).isTamed()
                    || !collarColors.contains(((EntityWolf) living).getCollarColor())) {
                return false;
            }
        }
        if (colors != null) {
            EnumDyeColor color = colorOf(living);
            if (color == null || !colors.contains(color)) {
                return false;
            }
        }
        if (baby != null && (living == null || living.isChild() != baby)) {
            return false;
        }
        if (health != null) {
            if (living == null) {
                return false;
            }
            int value = healthPercent
                    ? (int) (living.getHealth() * 100.0F / Math.max(1.0E-4F, living.getMaxHealth()))
                    : (int) living.getHealth();
            if (!health.contains(value)) {
                return false;
            }
        }
        if (sizes != null) {
            if (!(living instanceof EntitySlime) || !sizes.contains(((EntitySlime) living).getSlimeSize() - 1)) {
                return false;
            }
        }
        if (blocks != null && !matchesBlocks(subject)) {
            return false;
        }
        if (!nbt.isEmpty()) {
            net.minecraft.nbt.NBTTagCompound tag = subject.nbt();
            if (tag == null) {
                return false;
            }
            for (NbtCondition condition : nbt) {
                if (!condition.matches(tag)) {
                    return false;
                }
            }
        }
        World world = subject.world();
        if (moonPhase != null && (world == null || !moonPhase.contains(world.getMoonPhase()))) {
            return false;
        }
        if (dayTime != null && (world == null || !dayTime.contains((int) (world.getWorldTime() % 24000L)))) {
            return false;
        }
        if (weather != null) {
            if (world == null) {
                return false;
            }
            String now = world.isThundering() ? "thunder" : world.isRaining() ? "rain" : "clear";
            if (!weather.contains(now)) {
                return false;
            }
        }
        return true;
    }

    /** The block the subject is in or standing on, as Entity Texture Features checks it. */
    private boolean matchesBlocks(Subject subject) {
        World world = subject.world();
        if (world == null || subject.getEntity() == null && subject.getTile() == null) {
            return false;
        }
        BlockPos pos = subject.getEntity() != null ? new BlockPos(subject.getEntity()) : subject.getTile().getPos();
        return com.michaelsebero.mcpatcher.util.BlockMatcher.any(blocks, world.getBlockState(pos))
                || com.michaelsebero.mcpatcher.util.BlockMatcher.any(blocks, world.getBlockState(pos.down()));
    }

    private boolean matchesProfession(@Nullable EntityLivingBase living) {
        return Villagers.matches(professions, living);
    }

    @Nullable
    private static EnumDyeColor colorOf(@Nullable EntityLivingBase living) {
        if (living instanceof EntitySheep) {
            return ((EntitySheep) living).getFleeceColor();
        }
        if (living instanceof EntityLlama) {
            return ((EntityLlama) living).getColor();
        }
        if (living instanceof EntityShulker) {
            return ((EntityShulker) living).getColor();
        }
        if (living instanceof EntityWolf && ((EntityWolf) living).isTamed()) {
            return ((EntityWolf) living).getCollarColor();
        }
        return null;
    }

    /** Picks one of the variants for the subject, honouring the weights. */
    public int select(Subject subject) {
        int id = subject.randomId();
        if (cumulativeWeights == null) {
            return variants[id % variants.length];
        }
        int bucket = id % totalWeight;
        for (int i = 0; i < cumulativeWeights.length; i++) {
            if (bucket < cumulativeWeights[i]) {
                return variants[i];
            }
        }
        return variants[variants.length - 1];
    }
}
