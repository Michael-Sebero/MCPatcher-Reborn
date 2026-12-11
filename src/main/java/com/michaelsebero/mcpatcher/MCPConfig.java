package com.michaelsebero.mcpatcher;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Forge configuration ({@code config/mcpatcher-reborn.cfg}). Every feature can be switched off on
 * its own; changes take effect on the next resource reload (F3+T).
 */
@Config(modid = MCPatcherReborn.MOD_ID, name = "mcpatcher-reborn")
public final class MCPConfig {

    @Config.Comment("Random entity and block-entity textures (optifine/random/entity, optifine/mob, mcpatcher/mob).")
    public static boolean randomEntities = true;

    @Config.Comment("Custom entity models (optifine/cem/*.jem, *.jpm).")
    public static boolean customEntityModels = true;

    @Config.Comment("Emissive textures for entities and blocks (optifine/emissive.properties).")
    public static boolean emissiveTextures = true;

    @Config.Comment("Connected textures (optifine/ctm).")
    public static boolean connectedTextures = true;

    @Config.Comment("Natural textures: random rotation/flipping of block textures (optifine/natural.properties).")
    public static boolean naturalTextures = false;

    @Config.Comment({"Better grass: grass, mycelium and snowy sides take the top texture.",
            "OFF, FAST (all sides) or FANCY (only sides next to the same block one level down)."})
    public static BetterGrassMode betterGrass = BetterGrassMode.OFF;

    @Config.Comment("Custom item textures (optifine/cit).")
    public static boolean customItems = true;

    @Config.Comment("Custom colors: colormaps, lightmaps, sky/fog colors and color.properties.")
    public static boolean customColors = true;

    @Config.Comment("Custom sky layers (optifine/sky/world<N>).")
    public static boolean customSky = true;

    @Config.Comment("Custom texture animations (optifine/anim).")
    public static boolean customAnimations = true;

    @Config.Comment("Custom GUI textures (optifine/gui/container).")
    public static boolean customGuis = true;

    @Config.Comment("Custom loading screen backgrounds (optifine/gui/loading).")
    public static boolean customLoadingScreens = true;

    @Config.Comment("Random main menu panoramas (optifine/gui/background).")
    public static boolean customPanorama = true;

    @Config.Comment("Custom block render layers (optifine/block.properties).")
    public static boolean customBlockLayers = true;

    @Config.Comment("Custom fonts and character widths (optifine/font).")
    public static boolean customFonts = true;

    @Config.Comment("Random entity sounds (optifine/random/sound, esf).")
    public static boolean randomSounds = true;

    @Config.Comment("Log every resource-pack file each feature loads.")
    public static boolean debugLogging = false;

    public enum BetterGrassMode {
        OFF, FAST, FANCY
    }

    private MCPConfig() {
    }

    /** Keeps the static fields in sync when the config is edited through Forge's config GUI. */
    public static final class ChangeHandler {
        @SubscribeEvent
        public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if (MCPatcherReborn.MOD_ID.equals(event.getModID())) {
                ConfigManager.sync(MCPatcherReborn.MOD_ID, Config.Type.INSTANCE);
            }
        }
    }
}
