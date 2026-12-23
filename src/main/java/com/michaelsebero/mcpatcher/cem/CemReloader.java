package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.Reflect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;

import java.util.Map;

/**
 * Restores, loads and installs custom models on start-up and on every resource reload
 * (spec 3.2, 3.3).
 */
public final class CemReloader implements IResourceManagerReloadListener {

    public static final CemReloader INSTANCE = new CemReloader();

    private static final FieldRef ENTITY_RENDER_MAP =
            new FieldRef(RenderManager.class, "entityRenderMap", "field_78729_o");
    private static final FieldRef BLOCK_RENDER_MAP =
            new FieldRef(TileEntityRendererDispatcher.class, "renderers", "field_147559_m");

    private final RendererSwapper entitySwapper = new RendererSwapper();
    private final RendererSwapper blockSwapper = new RendererSwapper();
    private boolean active;

    private CemReloader() {
    }

    /** @return {@code true} if at least one replacement renderer was installed by the last load */
    public boolean isActive() {
        return active;
    }

    @Override
    public void onResourceManagerReload(IResourceManager resourceManager) {
        RenderManager renderManager = Minecraft.getMinecraft().getRenderManager();
        if (renderManager == null) {
            return;
        }
        reload(resourceManager, renderManager);
    }

    private void reload(IResourceManager resourceManager, RenderManager renderManager) {
        CemLog.resetWarnOnce();
        Map<Class<?>, Object> entityMap = rendererMap(ENTITY_RENDER_MAP, renderManager);
        Map<Class<?>, Object> blockMap = rendererMap(BLOCK_RENDER_MAP, TileEntityRendererDispatcher.instance);

        Installers.EDITS.undoAll();
        if (entityMap != null) {
            entitySwapper.restore(entityMap);
        }
        if (blockMap != null) {
            for (Object original : blockSwapper.restore(blockMap)) {
                // Re-binding resets static shortcuts such as TileEntitySkullRenderer.instance.
                ((TileEntitySpecialRenderer<?>) original).setRendererDispatcher(TileEntityRendererDispatcher.instance);
            }
        }
        active = false;
        ModelAnimator.clearAll();
        if (!com.michaelsebero.mcpatcher.MCPConfig.customEntityModels) {
            return;
        }

        ModelLoadSession session = new ModelLoadSession(new MinecraftResourceReader(resourceManager), renderManager,
                entityMap);
        for (ModelAdapter adapter : ModelAdapters.all()) {
            if ((adapter.isEntity() ? entityMap : blockMap) != null) {
                session.load(adapter);
            }
        }

        int installed = session.getEditedRenderers().size();
        for (Map.Entry<Class<?>, Object> replacement : session.getEntityRenderers().entrySet()) {
            entitySwapper.install(entityMap, replacement.getKey(), replacement.getValue());
            installed++;
        }
        for (Map.Entry<Class<?>, Object> replacement : session.getBlockRenderers().entrySet()) {
            blockSwapper.install(blockMap, replacement.getKey(), replacement.getValue());
            installed++;
        }
        active = installed > 0;
        if (active) {
            CemLog.LOG.info("Installed {} custom renderer(s)", installed);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<Class<?>, Object> rendererMap(FieldRef field, Object owner) {
        Object map = field.get(owner);
        return map instanceof Map ? (Map<Class<?>, Object>) map : null;
    }
}
