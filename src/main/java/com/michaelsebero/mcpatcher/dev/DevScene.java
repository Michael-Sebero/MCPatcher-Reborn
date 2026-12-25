package com.michaelsebero.mcpatcher.dev;

import com.michaelsebero.mcpatcher.util.MCPLog;
import com.mojang.authlib.GameProfile;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagFloat;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Development aid, off unless {@code -Dmcpatcher.devScene=<entity ids>} is set: opens a flat
 * creative world, places the listed mobs in a row (adults in front, babies behind, AI off), takes
 * screenshots from a few camera positions into {@code screenshots/devscene-*.png} and quits. Used
 * to check custom entity models without playing.
 * <p>
 * Besides entity ids the list takes {@code bed}, {@code player}, {@code player_slim} and
 * {@code hand} (the first-person arm). {@code +armor} after an id adds enchanted armor and, on
 * players, stuck arrows; {@code +pumpkin} puts a pumpkin on the head.
 * {@code sky@<dimension>@<time>} looks around high above the ground, for custom skies.
 * <p>
 * Optional: {@code -Dmcpatcher.devScene.walk=true} leaves the AI on so walk animations show;
 * {@code -Dmcpatcher.devScene.shots=front,3q} takes only the named shots;
 * {@code -Dmcpatcher.devScene.compare=true} then turns all resource packs off and takes the shots
 * again as {@code *-vanilla.png}.
 */
public final class DevScene {

    private static final String WORLD = "mcpatcher-devscene";
    private static final double GROUND = 4.0;
    private static final String HAND = "hand";

    /** Camera presets: x, y, z offsets from the row centre, yaw, pitch, name. */
    private static final Object[][] GROUP_CAMERAS = {
            {0.0, 3.8, -7.5, 0.0F, 12.0F, "front"},
            {-7.0, 3.8, 3.0, -90.0F, 10.0F, "side"},
    };

    /** Per-mob close-ups: offsets from the mob, yaw, pitch, suffix. */
    private static final Object[][] CLOSE_CAMERAS = {
            {-2.0, 1.9, -2.0, -45.0F, 25.0F, "3q"},
            {-2.6, 0.8, 0.0, -90.0F, 5.0F, "profile"},
            {0.0, 0.9, -1.7, 0.0F, 8.0F, "face"},
            {-1.2, 1.0, 2.8, -45.0F, 18.0F, "baby"},
    };

    /** Directions for {@code sky} entries: yaw, pitch, suffix. */
    private static final Object[][] SKY_VIEWS = {
            {180.0F, -15.0F, "north"},
            {-90.0F, -15.0F, "east"},
            {0.0F, -15.0F, "south"},
            {90.0F, -15.0F, "west"},
            {180.0F, -90.0F, "up"},
            {180.0F, 60.0F, "down"},
    };

    /** x, y, z, yaw, pitch, name and, for skies, dimension and time of day. */
    private final List<Object[]> cameras = new ArrayList<>();

    private final List<String> mobs = new ArrayList<>();
    private final boolean walk;
    private boolean hand;
    private boolean compare = Boolean.getBoolean("mcpatcher.devScene.compare");
    private String suffix = "";
    private int stage;
    private int ticks;
    private int camera;
    private boolean shotRequested;
    private volatile double originX;
    private volatile double originZ;

    private DevScene(String list, boolean walk, List<String> shots) {
        List<String[]> skies = new ArrayList<>();
        for (String id : list.split(",")) {
            if (HAND.equals(id.trim())) {
                hand = true;
            } else if (id.trim().startsWith("sky@")) {
                skies.add(id.trim().split("@"));
            } else if (!id.trim().isEmpty()) {
                mobs.add(id.trim());
            }
        }
        this.walk = walk;
        if (!mobs.isEmpty() || hand) {
            addMobCameras(shots);
        }
        for (String[] sky : skies) {
            for (Object[] view : SKY_VIEWS) {
                if (shots.isEmpty() || shots.contains((String) view[2])) {
                    cameras.add(new Object[]{0.0, 196.0, 0.0, view[0], view[1],
                            "sky" + sky[1].replace('-', 'm') + "-" + sky[2] + "-" + view[2],
                            Integer.valueOf(sky[1]), Long.valueOf(sky[2])});
                }
            }
        }
    }

    private void addMobCameras(List<String> shots) {
        double centre = (mobs.size() - 1) * 3.0 / 2.0;
        for (Object[] group : GROUP_CAMERAS) {
            cameras.add(new Object[]{centre + (Double) group[0], group[1], group[2], group[3], group[4], group[5]});
        }
        for (int i = 0; i < mobs.size(); i++) {
            for (Object[] close : CLOSE_CAMERAS) {
                double y = (Double) close[1] + ("villager".equals(mobs.get(i)) || "witch".equals(mobs.get(i))
                        ? ("baby".equals(close[5]) ? 0.0 : 0.7) : 0.0);
                cameras.add(new Object[]{i * 3.0 + (Double) close[0], y, close[2], close[3], close[4],
                        mobs.get(i) + "-" + close[5]});
            }
        }
        if (!shots.isEmpty()) {
            cameras.removeIf(preset -> {
                String name = (String) preset[5];
                return !shots.contains(name.substring(name.lastIndexOf('-') + 1));
            });
        }
        if (hand) {
            cameras.add(new Object[]{centre, 2.0, -7.5, 0.0F, 12.0F, HAND});
        }
    }

    private boolean showsHand() {
        return HAND.equals(cameras.get(Math.min(camera, cameras.size() - 1))[5]);
    }

    private boolean isSky() {
        return cameras.get(Math.min(camera, cameras.size() - 1)).length > 6;
    }

    /** Whether the time or dimension just changed, which has to load and fade in first. */
    private boolean isNewSky() {
        String name = (String) cameras.get(camera)[5];
        return camera == 0 || !((String) cameras.get(camera - 1)[5])
                .startsWith(name.substring(0, name.lastIndexOf('-') + 1));
    }

    /** The list entry without {@code +armor} or {@code +pumpkin}. */
    private static String idOf(String mob) {
        int extra = mob.indexOf('+');
        return extra < 0 ? mob : mob.substring(0, extra);
    }

    private static boolean isPlayer(String mob) {
        return idOf(mob).equals("player") || idOf(mob).equals("player_slim");
    }

    /** Registers the scene when the system property asks for it. */
    public static void registerIfRequested() {
        String list = System.getProperty("mcpatcher.devScene");
        if (list != null && !list.isEmpty()) {
            String shots = System.getProperty("mcpatcher.devScene.shots", "");
            MinecraftForge.EVENT_BUS.register(new DevScene(list, Boolean.getBoolean("mcpatcher.devScene.walk"),
                    shots.isEmpty() ? Collections.emptyList() : Arrays.asList(shots.split(","))));
            MCPLog.info("Dev scene enabled for {}", list);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        ticks++;
        mc.gameSettings.pauseOnLostFocus = false;
        if (stage >= 2 && stage <= 3 && mc.currentScreen != null) {
            mc.displayGuiScreen(null);
        }
        if (stage >= 2 && mc.world != null && !walk) {
            // AI is off, so nothing turns the body towards the spawn heading on the client
            for (Entity entity : mc.world.loadedEntityList) {
                if (entity instanceof EntityLiving || entity instanceof EntityOtherPlayerMP) {
                    EntityLivingBase living = (EntityLivingBase) entity;
                    living.rotationYaw = living.prevRotationYaw = 180.0F;
                    living.renderYawOffset = living.prevRenderYawOffset = 180.0F;
                    living.rotationYawHead = living.prevRotationYawHead = 180.0F;
                }
            }
        }
        switch (stage) {
            case 0:
                if (mc.currentScreen instanceof GuiMainMenu && ticks > 40) {
                    deleteWorld(new File(mc.gameDir, "saves/" + WORLD));
                    WorldSettings settings = new WorldSettings(1L, GameType.CREATIVE, false, false, WorldType.FLAT);
                    settings.enableCommands();
                    mc.launchIntegratedServer(WORLD, WORLD, settings);
                    next();
                }
                break;
            case 1:
                if (mc.world != null && mc.player != null && mc.getIntegratedServer() != null && ticks > 40) {
                    spawn(mc.getIntegratedServer());
                    spawnPlayers(mc);
                    mc.gameSettings.hideGUI = true;
                    mc.player.capabilities.isFlying = true;
                    next();
                }
                break;
            case 2:
                place(mc);
                if (ticks > 100) {
                    next();
                }
                break;
            case 3:
                place(mc);
                int delay = !isSky() ? 30 : isNewSky() ? 80 : 10;
                if (ticks == delay) {
                    shotRequested = true;
                } else if (ticks > delay + 2 && !shotRequested) {
                    camera++;
                    ticks = 0;
                    if (camera >= cameras.size() && compare) {
                        compare = false;
                        suffix = "-vanilla";
                        camera = 0;
                        stage = 2;
                        mc.getResourcePackRepository().setRepositories(new ArrayList<>());
                        mc.refreshResources();
                    } else if (camera >= cameras.size()) {
                        MCPLog.info("Dev scene finished");
                        next();
                    }
                }
                break;
            case 4:
                if (ticks > 10) {
                    mc.shutdown();
                }
                break;
            default:
                break;
        }
    }

    /** Daylight sets undead on fire; the scene is about models, so it is put out every tick. */
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.world.isRemote) {
            for (Entity entity : event.world.loadedEntityList) {
                if (entity instanceof EntityLiving && entity.isBurning()) {
                    entity.extinguish();
                }
            }
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END && shotRequested) {
            shotRequested = false;
            Minecraft mc = Minecraft.getMinecraft();
            String name = "devscene-" + cameras.get(camera)[5] + suffix + ".png";
            ScreenShotHelper.saveScreenshot(mc.gameDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            MCPLog.info("Dev scene screenshot {} ({} entities)", name, mc.world.loadedEntityList.size());
        }
    }

    private void next() {
        stage++;
        ticks = 0;
    }

    /** Players only exist on the client: other players that never move. */
    private void spawnPlayers(Minecraft mc) {
        BlockPos origin = mc.world.getSpawnPoint();
        for (int i = 0; i < mobs.size(); i++) {
            if (isPlayer(mobs.get(i))) {
                // the default skin is slim for odd UUID hashes
                long id = i * 2L + (idOf(mobs.get(i)).equals("player_slim") ? 1 : 0);
                EntityOtherPlayerMP player = new EntityOtherPlayerMP(mc.world,
                        new GameProfile(new UUID(0L, id), "Player" + i));
                player.setPositionAndRotation(origin.getX() + 0.5 + i * 3.0, GROUND, origin.getZ() + 0.5, 180.0F, 0.0F);
                equip(player, mobs.get(i));
                if (mobs.get(i).endsWith("+armor")) {
                    player.setArrowCountInEntity(12);
                }
                mc.world.addEntityToWorld(-1000 - i, player);
            }
        }
    }

    private static void equip(EntityLivingBase entity, String mob) {
        if (mob.endsWith("+armor")) {
            Item[] armor = {Items.IRON_HELMET, Items.LEATHER_CHESTPLATE, Items.IRON_LEGGINGS, Items.DIAMOND_BOOTS};
            for (Item item : armor) {
                ItemStack stack = new ItemStack(item);
                if (item == Items.DIAMOND_BOOTS) {
                    stack.addEnchantment(Enchantments.PROTECTION, 1);
                }
                entity.setItemStackToSlot(EntityLiving.getSlotForItemStack(stack), stack);
            }
        } else if (mob.endsWith("+pumpkin")) {
            entity.setItemStackToSlot(EntityEquipmentSlot.HEAD, new ItemStack(Blocks.PUMPKIN));
        }
    }

    /** Turned head and raised arm, so parts that ignore the pose stand out. */
    private static void pose(EntityArmorStand stand) {
        NBTTagCompound tag = stand.writeToNBT(new NBTTagCompound());
        tag.setBoolean("ShowArms", true);
        NBTTagCompound pose = new NBTTagCompound();
        pose.setTag("Head", angles(0.0F, 40.0F, 0.0F));
        pose.setTag("RightArm", angles(-90.0F, 0.0F, 0.0F));
        pose.setTag("LeftArm", angles(0.0F, 0.0F, -40.0F));
        tag.setTag("Pose", pose);
        stand.readFromNBT(tag);
    }

    private static NBTTagList angles(float x, float y, float z) {
        NBTTagList list = new NBTTagList();
        list.appendTag(new NBTTagFloat(x));
        list.appendTag(new NBTTagFloat(y));
        list.appendTag(new NBTTagFloat(z));
        return list;
    }

    /** Keeps the camera at the current preset; the move goes through the server, which owns it. */
    private void place(Minecraft mc) {
        Object[] preset = cameras.get(Math.min(camera, cameras.size() - 1));
        double x = originX + (Double) preset[0];
        // the camera is at eye height: offsets name where the eye goes
        double y = GROUND + (Double) preset[1] - mc.player.getEyeHeight();
        double z = originZ + (Double) preset[2];
        float yaw = (Float) preset[3];
        float pitch = (Float) preset[4];
        // spectators have no visible hand
        GameType mode = showsHand() ? GameType.CREATIVE : GameType.SPECTATOR;
        mc.gameSettings.hideGUI = !showsHand();
        IntegratedServer server = mc.getIntegratedServer();
        if (server != null && ticks % 5 == 1) {
            server.addScheduledTask(() -> {
                for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
                    if (player.interactionManager.getGameType() != mode) {
                        player.setGameType(mode);
                    }
                    player.capabilities.isFlying = true;
                    if (preset.length > 6) {
                        server.getWorld(0).setWorldTime((Long) preset[7]);
                        if (player.dimension != (Integer) preset[6]) {
                            player.changeDimension((Integer) preset[6], (world, entity, rotation) ->
                                    entity.setLocationAndAngles(x, y, z, yaw, pitch));
                        }
                    }
                    player.connection.setPlayerLocation(x, y, z, yaw, pitch);
                }
            });
        }
        mc.player.capabilities.isFlying = true;
        mc.player.motionX = 0.0;
        mc.player.motionY = 0.0;
        mc.player.motionZ = 0.0;
        mc.player.rotationYaw = yaw;
        mc.player.rotationPitch = pitch;
        mc.player.prevRotationYaw = mc.player.rotationYaw;
        mc.player.prevRotationPitch = mc.player.rotationPitch;
        mc.player.rotationYawHead = mc.player.rotationYaw;
    }

    private void spawn(IntegratedServer server) {
        server.addScheduledTask(() -> {
            WorldServer world = server.getWorld(0);
            net.minecraft.util.math.BlockPos origin = world.getSpawnPoint();
            originX = origin.getX() + 0.5;
            originZ = origin.getZ() + 0.5;
            world.setWorldTime(6000L);
            world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
            world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
            world.getGameRules().setOrCreateGameRule("doWeatherCycle", "false");
            for (int i = 0; i < mobs.size(); i++) {
                if (isPlayer(mobs.get(i))) {
                    continue;
                }
                if (mobs.get(i).equals("bed")) {
                    BlockPos foot = new BlockPos(originX + i * 3.0, GROUND, originZ);
                    IBlockState bed = Blocks.BED.getDefaultState().withProperty(BlockHorizontal.FACING, EnumFacing.SOUTH);
                    world.setBlockState(foot, bed.withProperty(BlockBed.PART, BlockBed.EnumPartType.FOOT), 2);
                    world.setBlockState(foot.south(), bed.withProperty(BlockBed.PART, BlockBed.EnumPartType.HEAD), 2);
                    continue;
                }
                for (int row = 0; row < 2; row++) {
                    // 1.13+ names of entities whose 1.12 id differs
                    String id = idOf(mobs.get(i));
                    id = "iron_golem".equals(id) ? "villager_golem" : "snow_golem".equals(id) ? "snowman"
                            : "evoker".equals(id) ? "evocation_illager" : "vindicator".equals(id) ? "vindication_illager"
                            : "illusioner".equals(id) ? "illusion_illager" : "zombified_piglin".equals(id) ? "zombie_pigman"
                            : "mooshroom".equals(id) ? "mooshroom" : id;
                    Entity entity = EntityList.createEntityByIDFromName(new ResourceLocation(id), world);
                    if (entity == null) {
                        MCPLog.warn("Dev scene: unknown entity {}", mobs.get(i));
                        break;
                    }
                    if (row == 1) {
                        if (!(entity instanceof EntityAgeable)) {
                            break;
                        }
                        ((EntityAgeable) entity).setGrowingAge(-1000000);
                    }
                    // facing the front camera (south-facing yaw 180 looks towards -z)
                    entity.setLocationAndAngles(originX + i * 3.0, GROUND, originZ + row * 4.0, 180.0F, 0.0F);
                    entity.setRotationYawHead(180.0F);
                    if (entity instanceof EntityLiving) {
                        EntityLiving living = (EntityLiving) entity;
                        living.renderYawOffset = 180.0F;
                        living.enablePersistence();
                        living.setNoAI(!walk);
                    }
                    if (entity instanceof EntityArmorStand) {
                        pose((EntityArmorStand) entity);
                    }
                    if (entity instanceof EntityLivingBase) {
                        equip((EntityLivingBase) entity, mobs.get(i));
                    }
                    boolean spawned = world.spawnEntity(entity);
                    if (!spawned) {
                        MCPLog.warn("Dev scene: could not spawn {}", entity);
                    }
                }
            }
        });
    }

    private static void deleteWorld(File dir) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File file : files) {
                deleteWorld(file);
            }
        }
        if (dir.exists() && !dir.delete()) {
            MCPLog.warn("Dev scene: could not delete {}", dir);
        }
    }
}
