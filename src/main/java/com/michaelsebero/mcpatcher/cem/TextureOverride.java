package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.Reflect;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;

/**
 * Custom texture of a {@code .jem} file for living-entity adapters (spec 8.3). The entity's normal
 * texture is obtained through the renderer's protected {@code getEntityTexture}, resolved once
 * into a {@link MethodHandle}.
 */
final class TextureOverride {

    private static final MethodType GET_TEXTURE_TYPE =
            MethodType.methodType(ResourceLocation.class, Render.class, Entity.class);

    private static MethodHandle getEntityTexture;
    private static boolean lookedUp;
    private static boolean broken;

    private final ResourceLocation texture;

    TextureOverride(ResourceLocation texture) {
        this.texture = texture;
    }

    /** @return {@code true} if the renderer's normal texture can be determined (warns once if not) */
    static boolean isSupported() {
        if (!lookedUp) {
            lookedUp = true;
            Method method = Reflect.findMethod(Render.class, "getEntityTexture", "func_110775_a", Entity.class);
            if (method != null) {
                try {
                    getEntityTexture = MethodHandles.lookup().unreflect(method).asType(GET_TEXTURE_TYPE);
                } catch (IllegalAccessException e) {
                    CemLog.LOG.warn("Cannot access getEntityTexture: {}", e.toString());
                }
            }
        }
        if (getEntityTexture == null || broken) {
            CemLog.warnOnce("texture-override", "Custom textures are disabled: the entity texture cannot be restored");
            return false;
        }
        return true;
    }

    /**
     * Binds the custom texture if a living entity is being rendered.
     *
     * @return the texture to rebind after drawing, or {@code null} if nothing was bound
     */
    ResourceLocation bind() {
        EntityLivingBase entity = RenderContext.getEntity();
        RenderLivingBase<?> renderer = RenderContext.getRenderer();
        if (entity == null || renderer == null || getEntityTexture == null || broken) {
            return null;
        }
        ResourceLocation normal;
        try {
            normal = (ResourceLocation) getEntityTexture.invokeExact((Render<?>) renderer, (Entity) entity);
        } catch (Throwable error) {
            broken = true;
            CemLog.warnOnce("texture-override-call", "Custom textures disabled: getEntityTexture failed: " + error);
            return null;
        }
        if (normal == null) {
            return null;
        }
        renderer.bindTexture(texture);
        return normal;
    }

    /** Rebinds the entity's normal texture returned by {@link #bind()}. */
    void restore(ResourceLocation normal) {
        RenderLivingBase<?> renderer = RenderContext.getRenderer();
        if (renderer != null) {
            renderer.bindTexture(normal);
        }
    }
}
