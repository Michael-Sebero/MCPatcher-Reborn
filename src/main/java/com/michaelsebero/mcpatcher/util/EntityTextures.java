package com.michaelsebero.mcpatcher.util;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;

/** Calls a renderer's protected {@code getEntityTexture}, resolved once into a method handle. */
public final class EntityTextures {

    private static final MethodType TYPE = MethodType.methodType(ResourceLocation.class, Render.class, Entity.class);
    private static MethodHandle handle;
    private static boolean resolved;
    private static boolean broken;

    private EntityTextures() {
    }

    /** @return the renderer's texture for the entity, or {@code null} if unknown */
    @Nullable
    public static ResourceLocation get(Render<?> renderer, Entity entity) {
        if (!resolved) {
            resolved = true;
            Method method = Reflect.findMethod(Render.class, "getEntityTexture", "func_110775_a", Entity.class);
            if (method != null) {
                try {
                    handle = MethodHandles.lookup().unreflect(method).asType(TYPE);
                } catch (IllegalAccessException e) {
                    MCPLog.warn("Cannot access Render.getEntityTexture: {}", e.toString());
                }
            }
        }
        if (handle == null || broken) {
            return null;
        }
        try {
            return (ResourceLocation) handle.invokeExact(renderer, entity);
        } catch (Throwable error) {
            broken = true;
            MCPLog.warn("Render.getEntityTexture failed; emissive entity textures are disabled: {}", error.toString());
            return null;
        }
    }
}
