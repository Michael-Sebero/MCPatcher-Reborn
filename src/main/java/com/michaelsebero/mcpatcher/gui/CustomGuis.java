package com.michaelsebero.mcpatcher.gui;

import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.random.Villagers;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.block.Block;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiEnchantment;
import net.minecraft.client.gui.GuiHopper;
import net.minecraft.client.gui.GuiMerchant;
import net.minecraft.client.gui.GuiRepair;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiBeacon;
import net.minecraft.client.gui.inventory.GuiBrewingStand;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiDispenser;
import net.minecraft.client.gui.inventory.GuiFurnace;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.gui.inventory.GuiScreenHorseInventory;
import net.minecraft.client.gui.inventory.GuiShulkerBox;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityDonkey;
import net.minecraft.entity.passive.EntityLlama;
import net.minecraft.entity.passive.EntityMule;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IWorldNameable;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Custom GUIs ({@code optifine/gui/container/*.properties}): container screens get textures
 * chosen by container type, custom name, biome, height and container-specific properties.
 * <p>
 * The block or entity the player was looking at when a screen opened identifies the container.
 * While the screen draws, {@link #redirect} swaps its textures.
 */
public final class CustomGuis {

    private static volatile List<GuiRule> rules = Collections.emptyList();

    @Nullable
    private static GuiScreen screen;
    @Nullable
    private static BlockPos openedPos;
    @Nullable
    private static Entity openedEntity;
    @Nullable
    private static Map<ResourceLocation, ResourceLocation> active;
    @Nullable
    private static Map<ResourceLocation, ResourceLocation> forScreen;
    private static boolean drawing;

    private CustomGuis() {
    }

    public static void reload() {
        rules = Collections.emptyList();
        screen = null;
        forScreen = null;
        if (!MCPConfig.customGuis) {
            return;
        }
        List<GuiRule> list = new ArrayList<>();
        for (String dir : new String[]{"optifine/gui/container", "mcpatcher/gui/container"}) {
            for (ResourceLocation file : Resources.list(dir, ".properties")) {
                Properties p = Resources.properties(file);
                GuiRule rule = p == null ? null : GuiRule.parse(file, p);
                if (rule != null) {
                    list.add(rule);
                }
            }
        }
        list.sort((a, b) -> a.file.toString().compareTo(b.file.toString()));
        if (!list.isEmpty()) {
            MCPLog.info("Loaded {} custom GUI rules", list.size());
        }
        rules = list;
    }

    /** Called when a screen opens: remembers what the player was looking at. */
    public static void onOpen(@Nullable GuiScreen gui) {
        screen = null;
        forScreen = null;
        openedPos = null;
        openedEntity = null;
        if (gui == null || rules.isEmpty()) {
            return;
        }
        RayTraceResult hit = Minecraft.getMinecraft().objectMouseOver;
        if (hit != null) {
            if (hit.typeOfHit == RayTraceResult.Type.BLOCK) {
                openedPos = hit.getBlockPos();
            } else if (hit.typeOfHit == RayTraceResult.Type.ENTITY) {
                openedEntity = hit.entityHit;
            }
        }
    }

    public static void beginDraw(GuiScreen gui) {
        if (rules.isEmpty()) {
            return;
        }
        if (gui != screen) {
            screen = gui;
            forScreen = select(gui);
        }
        active = forScreen;
        drawing = active != null;
    }

    public static void endDraw() {
        drawing = false;
        active = null;
    }

    public static boolean isActive() {
        return drawing;
    }

    public static ResourceLocation redirect(ResourceLocation location) {
        Map<ResourceLocation, ResourceLocation> map = active;
        if (map == null) {
            return location;
        }
        ResourceLocation replacement = map.get(location);
        return replacement != null ? replacement : location;
    }

    @Nullable
    private static GuiRule.Container containerOf(GuiScreen gui) {
        if (gui instanceof GuiRepair) {
            return GuiRule.Container.ANVIL;
        } else if (gui instanceof GuiBeacon) {
            return GuiRule.Container.BEACON;
        } else if (gui instanceof GuiBrewingStand) {
            return GuiRule.Container.BREWING_STAND;
        } else if (gui instanceof GuiChest) {
            return GuiRule.Container.CHEST;
        } else if (gui instanceof GuiCrafting) {
            return GuiRule.Container.CRAFTING;
        } else if (gui instanceof GuiDispenser) {
            return GuiRule.Container.DISPENSER;
        } else if (gui instanceof GuiEnchantment) {
            return GuiRule.Container.ENCHANTMENT;
        } else if (gui instanceof GuiFurnace) {
            return GuiRule.Container.FURNACE;
        } else if (gui instanceof GuiHopper) {
            return GuiRule.Container.HOPPER;
        } else if (gui instanceof GuiScreenHorseInventory) {
            return GuiRule.Container.HORSE;
        } else if (gui instanceof GuiMerchant) {
            return GuiRule.Container.VILLAGER;
        } else if (gui instanceof GuiShulkerBox) {
            return GuiRule.Container.SHULKER_BOX;
        } else if (gui instanceof GuiContainerCreative) {
            return GuiRule.Container.CREATIVE;
        } else if (gui instanceof GuiInventory) {
            return GuiRule.Container.INVENTORY;
        }
        return null;
    }

    @Nullable
    private static Map<ResourceLocation, ResourceLocation> select(GuiScreen gui) {
        GuiRule.Container container = containerOf(gui);
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (container == null || world == null || mc.player == null) {
            return null;
        }
        boolean usesEntity = container == GuiRule.Container.HORSE || container == GuiRule.Container.VILLAGER;
        boolean usesPlayer = container == GuiRule.Container.CREATIVE || container == GuiRule.Container.INVENTORY;
        Entity entity = usesEntity ? openedEntity : null;
        BlockPos pos = usesPlayer ? new BlockPos(mc.player) : entity != null ? new BlockPos(entity) : openedPos;
        if (pos == null) {
            pos = new BlockPos(mc.player);
        }
        for (GuiRule rule : rules) {
            if (rule.container == container && matches(rule, gui, world, pos, entity)) {
                MCPLog.debug("Custom GUI {} for {}", rule.file, gui.getClass().getSimpleName());
                return rule.textures;
            }
        }
        return null;
    }

    private static boolean matches(GuiRule rule, GuiScreen gui, World world, BlockPos pos, @Nullable Entity entity) {
        if (rule.biomes != null && !rule.biomes.matches(world.getBiome(pos))) {
            return false;
        }
        if (rule.heights != null && !rule.heights.contains(pos.getY())) {
            return false;
        }
        if (rule.name != null && !rule.name.matches(customName(world, pos, entity))) {
            return false;
        }
        Block block = world.getBlockState(pos).getBlock();
        switch (rule.container) {
            case CHEST:
                if (rule.large != null && rule.large != isLarge(gui)) {
                    return false;
                }
                if (rule.trapped != null && rule.trapped != (block == Blocks.TRAPPED_CHEST)) {
                    return false;
                }
                if (rule.ender != null && rule.ender != (block == Blocks.ENDER_CHEST)) {
                    return false;
                }
                if (rule.christmas != null && rule.christmas != isChristmas()) {
                    return false;
                }
                return true;
            case BEACON:
                if (rule.levels != null) {
                    TileEntity tile = world.getTileEntity(pos);
                    int levels = tile instanceof IInventory ? ((IInventory) tile).getField(0) : -1;
                    return rule.levels.contains(levels);
                }
                return true;
            case DISPENSER:
                if (rule.variants != null) {
                    return rule.variants.contains(block == Blocks.DROPPER ? "dropper" : "dispenser");
                }
                return true;
            case SHULKER_BOX:
                if (rule.colors != null) {
                    if (!(block instanceof BlockShulkerBox)) {
                        return false;
                    }
                    return rule.colors.contains(BlockShulkerBox.getColorFromBlock(block));
                }
                return true;
            case HORSE:
                if (rule.variants != null && !rule.variants.contains(horseVariant(entity))) {
                    return false;
                }
                if (rule.colors != null) {
                    EnumDyeColor carpet = entity instanceof EntityLlama ? ((EntityLlama) entity).getColor() : null;
                    return carpet != null && rule.colors.contains(carpet);
                }
                return true;
            case VILLAGER:
                if (rule.professions != null) {
                    return entity instanceof EntityVillager && Villagers.matches(rule.professions, entity);
                }
                return true;
            default:
                return true;
        }
    }

    private static boolean isLarge(GuiScreen gui) {
        if (gui instanceof GuiContainer) {
            int slots = ((GuiContainer) gui).inventorySlots.inventorySlots.size();
            return slots - 36 > 27;
        }
        return false;
    }

    private static boolean isChristmas() {
        Calendar now = Calendar.getInstance();
        return now.get(Calendar.MONTH) == Calendar.DECEMBER && now.get(Calendar.DAY_OF_MONTH) >= 24
                && now.get(Calendar.DAY_OF_MONTH) <= 26;
    }

    private static String horseVariant(@Nullable Entity entity) {
        if (entity instanceof EntityLlama) {
            return "llama";
        }
        if (entity instanceof EntityDonkey) {
            return "donkey";
        }
        if (entity instanceof EntityMule) {
            return "mule";
        }
        return "horse";
    }

    @Nullable
    private static String customName(World world, BlockPos pos, @Nullable Entity entity) {
        if (entity != null) {
            return entity.hasCustomName() ? entity.getCustomNameTag() : null;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof IWorldNameable && ((IWorldNameable) tile).hasCustomName()) {
            return ((IWorldNameable) tile).getName();
        }
        return null;
    }
}
