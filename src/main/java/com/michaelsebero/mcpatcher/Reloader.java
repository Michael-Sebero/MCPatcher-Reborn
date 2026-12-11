package com.michaelsebero.mcpatcher;

import com.michaelsebero.mcpatcher.anim.TextureAnimations;
import com.michaelsebero.mcpatcher.block.BlockLayers;
import com.michaelsebero.mcpatcher.cem.CemLog;
import com.michaelsebero.mcpatcher.cem.CemReloader;
import com.michaelsebero.mcpatcher.colors.CustomColors;
import com.michaelsebero.mcpatcher.emissive.EmissiveTextures;
import com.michaelsebero.mcpatcher.font.CustomFonts;
import com.michaelsebero.mcpatcher.gui.CustomGuis;
import com.michaelsebero.mcpatcher.gui.CustomPanorama;
import com.michaelsebero.mcpatcher.gui.LoadingScreens;
import com.michaelsebero.mcpatcher.random.RandomEntities;
import com.michaelsebero.mcpatcher.sky.CustomSky;
import com.michaelsebero.mcpatcher.sound.RandomSounds;
import com.michaelsebero.mcpatcher.util.MCPLog;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;

/**
 * Reloads every feature after the vanilla listeners (textures, sounds, models) have run.
 * Features whose data must exist before the block atlas is stitched (connected textures, custom
 * items, natural textures, emissive block sprites, block layers) load from the atlas hook in
 * {@link com.michaelsebero.mcpatcher.block.SpriteHooks} instead.
 */
public final class Reloader implements IResourceManagerReloadListener {

    public static final Reloader INSTANCE = new Reloader();

    private Reloader() {
    }

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        long start = System.currentTimeMillis();
        MCPLog.resetWarnOnce();
        CemLog.resetWarnOnce();
        run("random entities", RandomEntities::reload);
        run("emissive textures", EmissiveTextures::reload);
        run("custom entity models", () -> CemReloader.INSTANCE.onResourceManagerReload(resourceManager));
        run("emissive layers", EmissiveTextures::installLayers);
        run("custom colors", CustomColors::reload);
        run("custom sky", CustomSky::reload);
        run("texture animations", TextureAnimations::reload);
        run("custom GUIs", CustomGuis::reload);
        run("loading screens", LoadingScreens::reload);
        run("panorama", CustomPanorama::reload);
        run("fonts", CustomFonts::reload);
        run("random sounds", RandomSounds::reload);
        run("block layers", BlockLayers::reload);
        MCPLog.info("Resource packs loaded in {} ms", System.currentTimeMillis() - start);
    }

    /** Runs one feature's reload; a failure is logged and never stops the others. */
    public static void run(String feature, Runnable action) {
        try {
            action.run();
        } catch (Throwable error) {
            MCPLog.LOG.error("MCPatcher: reloading {} failed", feature, error);
        }
    }
}
