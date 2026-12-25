package com.michaelsebero.mcpatcher.sky;

import com.michaelsebero.mcpatcher.util.BiomeMatcher;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Parse;
import com.michaelsebero.mcpatcher.util.RangeList;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/** Where and in which weather a sky layer shows, with smooth changes between the two states. */
final class SkyConditions {

    private static final int RAIN = 0;
    private static final int SNOW = 1;
    private static final int DRY = 2;

    @Nullable
    private final BiomeMatcher biomes;
    private final boolean otherBiomes;
    private final Range x;
    private final Range y;
    private final Range z;
    @Nullable
    private final List<Potion> effects;
    private final boolean effectsInverted;
    private final boolean visibleUnderwater;
    private final boolean showInDenseFog;
    private final float fadeIn;
    private final float fadeOut;

    private boolean clear;
    private final boolean[] rain = new boolean[3];
    private final boolean[] thunder = new boolean[3];

    private final float[] precipitation = new float[3];
    private float place = -1.0F;
    private long lastTime;
    private World lastWorld;

    SkyConditions(ResourceLocation file, Properties p) {
        String biomeList = p.getProperty("biomes");
        List<String> named = new ArrayList<>();
        boolean fallback = false;
        for (String token : Parse.tokens(biomeList)) {
            if (token.equalsIgnoreCase("default")) {
                fallback = true;
            } else {
                named.add(token);
            }
        }
        this.otherBiomes = fallback;
        this.biomes = BiomeMatcher.parse(String.join(" ", named));
        this.x = new Range(p.getProperty("xRange"));
        this.y = new Range(p.getProperty("heights"));
        this.z = new Range(p.getProperty("zRange"));

        List<Potion> potions = new ArrayList<>();
        boolean inverted = false;
        String[] effectNames = Parse.tokens(p.getProperty("effects"));
        for (String name : effectNames) {
            if (name.startsWith("!")) {
                inverted = true;
                name = name.substring(1);
            }
            Potion potion = Potion.getPotionFromResourceLocation(name);
            if (potion == null) {
                MCPLog.warn("{}: unknown effect '{}'", file, name);
            } else {
                potions.add(potion);
            }
        }
        this.effects = effectNames.length == 0 ? null : potions;
        this.effectsInverted = inverted;
        this.visibleUnderwater = Parse.bool(p.getProperty("visibleUnderwater"), true);
        this.showInDenseFog = Parse.bool(p.getProperty("showInDenseFog"), true);

        float transition = Parse.decimal(p.getProperty("transition"), 1.0F);
        this.fadeIn = Math.max(0.0F, Parse.decimal(p.getProperty("transitionIn"), transition));
        this.fadeOut = Math.max(0.0F, Parse.decimal(p.getProperty("transitionOut"), transition));

        for (String token : Parse.tokens(p.getProperty("weather", "clear").toLowerCase(Locale.ROOT))) {
            weather(file, token);
        }
    }

    private void weather(ResourceLocation file, String token) {
        switch (token) {
            case "clear":
                clear = true;
                break;
            case "rain":
                rain[RAIN] = rain[SNOW] = rain[DRY] = true;
                break;
            case "thunder":
                thunder[RAIN] = thunder[SNOW] = thunder[DRY] = true;
                break;
            case "rain_biome":
                rain[RAIN] = true;
                break;
            case "rain_thunder":
                thunder[RAIN] = true;
                break;
            case "snow":
                rain[SNOW] = true;
                break;
            case "snow_thunder":
                thunder[SNOW] = true;
                break;
            case "dry":
                rain[DRY] = true;
                break;
            case "dry_thunder":
                thunder[DRY] = true;
                break;
            default:
                MCPLog.warn("{}: unknown weather '{}'", file, token);
        }
    }

    boolean names(Biome biome) {
        return biomes != null && biomes.names(biome);
    }

    /** @return how visible the layer is here and in this weather, 0-1 */
    float strength(World world, List<SkyLayer> layers, float partialTicks) {
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        if (viewer == null) {
            return 0.0F;
        }
        if (world != lastWorld) {
            lastWorld = world;
            place = -1.0F;
        }
        long now = System.currentTimeMillis();
        float seconds = (now - lastTime) / 1000.0F;
        lastTime = now;

        BlockPos pos = new BlockPos(viewer);
        Biome biome = world.getBiome(pos);
        boolean snap = place < 0.0F;
        boolean allowed = matchesBiome(biome, layers) && x.contains(pos.getX()) && y.contains(pos.getY())
                && z.contains(pos.getZ()) && matchesEffects(viewer) && matchesView(world, viewer, pos, partialTicks);
        place = approach(place, allowed, seconds, snap);

        int kind = precipitation(world, biome, pos);
        for (int i = 0; i < 3; i++) {
            precipitation[i] = approach(precipitation[i], i == kind, seconds, snap);
        }
        return place * weather(world.getRainStrength(partialTicks), world.getThunderStrength(partialTicks));
    }

    private float approach(float value, boolean on, float seconds, boolean snap) {
        float time = on ? fadeIn : fadeOut;
        if (snap || time <= 0.0F) {
            return on ? 1.0F : 0.0F;
        }
        return on ? Math.min(1.0F, value + seconds / time) : Math.max(0.0F, value - seconds / time);
    }

    private boolean matchesBiome(Biome biome, List<SkyLayer> layers) {
        if (biomes == null && !otherBiomes || biomes != null && biomes.matches(biome)) {
            return true;
        }
        if (!otherBiomes) {
            return false;
        }
        for (SkyLayer layer : layers) {
            if (layer.conditions.names(biome)) {
                return false;
            }
        }
        return true;
    }

    private boolean matchesEffects(Entity viewer) {
        if (effects == null) {
            return true;
        }
        if (viewer instanceof EntityLivingBase) {
            for (Potion effect : effects) {
                if (((EntityLivingBase) viewer).isPotionActive(effect)) {
                    return !effectsInverted;
                }
            }
        }
        return effectsInverted;
    }

    private boolean matchesView(World world, Entity viewer, BlockPos pos, float partialTicks) {
        if (!visibleUnderwater && ActiveRenderInfo.getBlockStateAtEntityViewpoint(world, viewer, partialTicks)
                .getMaterial() == Material.WATER) {
            return false;
        }
        return showInDenseFog || !world.provider.doesXZShowFog(pos.getX(), pos.getZ())
                && !Minecraft.getMinecraft().ingameGUI.getBossOverlay().shouldCreateFog();
    }

    private static int precipitation(World world, Biome biome, BlockPos pos) {
        if (!biome.canRain() && !biome.getEnableSnow()) {
            return DRY;
        }
        float temperature = world.getBiomeProvider().getTemperatureAtHeight(biome.getTemperature(pos), pos.getY());
        return temperature >= 0.15F ? RAIN : SNOW;
    }

    private float weather(float rainStrength, float thunderStrength) {
        if (rainStrength > 0.0F) {
            thunderStrength /= rainStrength;
        }
        float rainShare = 0.0F;
        float thunderShare = 0.0F;
        float total = 0.0F;
        for (int i = 0; i < 3; i++) {
            total += precipitation[i];
            rainShare += rain[i] ? precipitation[i] : 0.0F;
            thunderShare += thunder[i] ? precipitation[i] : 0.0F;
        }
        if (total > 0.0F) {
            rainShare /= total;
            thunderShare /= total;
        }
        float f = clear ? 1.0F - rainStrength : 0.0F;
        f += rainShare * (rainStrength - thunderStrength) + thunderShare * thunderStrength;
        return Math.max(0.0F, Math.min(1.0F, f));
    }

    /** Coordinate ranges; a leading {@code !} inverts them. */
    private static final class Range {
        @Nullable
        private final RangeList list;
        private final boolean inverted;

        Range(@Nullable String text) {
            inverted = text != null && text.startsWith("!");
            list = RangeList.parse(inverted ? text.substring(1) : text);
        }

        boolean contains(int value) {
            return list == null || list.contains(value) != inverted;
        }
    }
}
