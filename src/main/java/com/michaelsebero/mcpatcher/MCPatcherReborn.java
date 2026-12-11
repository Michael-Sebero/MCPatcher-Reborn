package com.michaelsebero.mcpatcher;

import com.michaelsebero.mcpatcher.cem.RenderContext;
import com.michaelsebero.mcpatcher.util.MCPLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import org.spongepowered.asm.mixin.MixinEnvironment;

/**
 * MCPatcher Reborn: OptiFine's resource-pack features (without shaders) as a standalone,
 * client-only Forge mod. Every feature reads the OptiFine directory layout
 * ({@code assets/<namespace>/optifine/...}) and, where MCPatcher used one, the older
 * {@code mcpatcher/...} layout.
 */
@Mod(modid = MCPatcherReborn.MOD_ID, name = MCPatcherReborn.NAME, version = MCPatcherReborn.VERSION,
        clientSideOnly = true, acceptedMinecraftVersions = "[1.12,1.13)",
        dependencies = "required-after:mixinbooter")
public final class MCPatcherReborn {

    public static final String MOD_ID = "mcpatcher";
    public static final String NAME = "MCPatcher Reborn";
    public static final String VERSION = "1.0.0";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new MCPConfig.ChangeHandler());
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        MinecraftForge.EVENT_BUS.register(new RenderContext.EventHandler());
        com.michaelsebero.mcpatcher.dev.DevScene.registerIfRequested();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        IResourceManager resourceManager = Minecraft.getMinecraft().getResourceManager();
        if (resourceManager instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) resourceManager).registerReloadListener(Reloader.INSTANCE);
        } else {
            MCPLog.warn("Resource manager is not reloadable; resource packs are read only once at start-up");
        }
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        Reloader.INSTANCE.onResourceManagerReload(Minecraft.getMinecraft().getResourceManager());
        if (Boolean.getBoolean("mcpatcher.auditMixins")) {
            // development check: loads every mixin target now, so a broken injection fails at start-up
            MixinEnvironment.getCurrentEnvironment().audit();
            MCPLog.info("Mixin audit finished");
        }
    }
}
