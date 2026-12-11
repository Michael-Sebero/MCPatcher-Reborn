package com.michaelsebero.mcpatcher.dev;

import com.michaelsebero.mcpatcher.util.MCPLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Development aid, off unless {@code -Dmcpatcher.devScene=<entity ids>} is set: opens a flat
 * creative world, places the listed mobs in a row (adults in front, babies behind, AI off), takes
 * screenshots from a few camera positions into {@code screenshots/devscene-*.png} and quits. Used
 * to check custom entity models without playing.
 * <p>
 * Optional: {@code -Dmcpatcher.devScene.walk=true} leaves the AI on so walk animations show.
 */
public final class DevScene {

    private static final String WORLD = "mcpatcher-devscene";
    private static final double GROUND = 4.0;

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

    private final List<Object[]> cameras = new ArrayList<>();

    private final List<String> mobs = new ArrayList<>();
    private final boolean walk;
    private int stage;
    private int ticks;
    private int camera;
    private boolean shotRequested;
    private volatile double originX;
    private volatile double originZ;

    private DevScene(String list, boolean walk) {
        for (String id : list.split(",")) {
            if (!id.trim().isEmpty()) {
                mobs.add(id.trim());
            }
        }
        this.walk = walk;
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
    }

    /** Registers the scene when the system property asks for it. */
    public static void registerIfRequested() {
        String list = System.getProperty("mcpatcher.devScene");
        if (list != null && !list.isEmpty()) {
            MinecraftForge.EVENT_BUS.register(new DevScene(list, Boolean.getBoolean("mcpatcher.devScene.walk")));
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
                if (entity instanceof EntityLiving) {
                    EntityLiving living = (EntityLiving) entity;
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
                if (ticks == 30) {
                    shotRequested = true;
                } else if (ticks > 32 && !shotRequested) {
                    camera++;
                    ticks = 0;
                    if (camera >= cameras.size()) {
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
            String name = "devscene-" + cameras.get(camera)[5] + ".png";
            ScreenShotHelper.saveScreenshot(mc.gameDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            MCPLog.info("Dev scene screenshot {} ({} entities)", name, mc.world.loadedEntityList.size());
        }
    }

    private void next() {
        stage++;
        ticks = 0;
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
        IntegratedServer server = mc.getIntegratedServer();
        if (server != null && ticks % 5 == 1) {
            server.addScheduledTask(() -> {
                for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
                    if (player.interactionManager.getGameType() != GameType.SPECTATOR) {
                        player.setGameType(GameType.SPECTATOR);
                    }
                    player.capabilities.isFlying = true;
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
                for (int row = 0; row < 2; row++) {
                    // 1.13+ names of entities whose 1.12 id differs
                    String id = mobs.get(i);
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
