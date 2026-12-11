package com.michaelsebero.mcpatcher;

import com.michaelsebero.mcpatcher.anim.TextureAnimations;
import com.michaelsebero.mcpatcher.block.QuadPipeline;
import com.michaelsebero.mcpatcher.block.SpriteHooks;
import com.michaelsebero.mcpatcher.cit.CustomItems;
import com.michaelsebero.mcpatcher.colors.CustomColors;
import com.michaelsebero.mcpatcher.gui.CustomGuis;
import com.michaelsebero.mcpatcher.gui.CustomPanorama;
import com.michaelsebero.mcpatcher.random.SpawnData;
import com.michaelsebero.mcpatcher.sound.RandomSounds;
import com.michaelsebero.mcpatcher.util.MCPLog;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/** Forge event hooks shared by the features. */
public final class ClientEvents {

    @SubscribeEvent
    public void onStitchPost(TextureStitchEvent.Post event) {
        TextureMap map = event.getMap();
        try {
            SpriteHooks.afterStitch(map);
        } catch (RuntimeException e) {
            MCPLog.LOG.error("Post-stitch processing failed", e);
        }
    }

    @SubscribeEvent
    public void onModelBake(ModelBakeEvent event) {
        CustomItems.clearModels();
        QuadPipeline.clearCache();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGuiOpen(GuiOpenEvent event) {
        if (event.isCanceled()) {
            return;
        }
        CustomGuis.onOpen(event.getGui());
        if (event.getGui() instanceof GuiMainMenu) {
            CustomPanorama.onTitleScreen();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrawScreenPre(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (!event.isCanceled()) {
            CustomGuis.beginDraw(event.getGui());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onDrawScreenPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        CustomGuis.endDraw();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !Minecraft.getMinecraft().isGamePaused()) {
            TextureAnimations.tick();
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (event.getWorld().isRemote && entity instanceof SpawnData) {
            ((SpawnData) entity).mcpatcher$captureSpawn();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onPlaySound(PlaySoundEvent event) {
        if (event.getResultSound() != null) {
            event.setResultSound(RandomSounds.onPlay(event.getResultSound()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onFogColors(EntityViewRenderEvent.FogColors event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = event.getEntity();
        if (mc.world == null || viewer == null) {
            return;
        }
        boolean underwater = event.getState().getMaterial() == Material.WATER;
        float[] color = CustomColors.eventFogColor(mc.world, viewer, underwater,
                event.getRed(), event.getGreen(), event.getBlue());
        if (color != null) {
            event.setRed(color[0]);
            event.setGreen(color[1]);
            event.setBlue(color[2]);
        }
    }
}
