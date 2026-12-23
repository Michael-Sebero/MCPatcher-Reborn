package com.michaelsebero.mcpatcher.render;

import com.michaelsebero.mcpatcher.random.Subject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * What is being rendered right now on the client thread: the entity or block entity (for random
 * textures) and the last texture bound for it (for emissive overlays). Maintained by the render
 * dispatcher mixins.
 */
public final class RenderState {

    private static final Deque<Frame> STACK = new ArrayDeque<>();
    private static Frame current;
    private static long nextId = 1;

    private RenderState() {
    }

    public static void push(Entity entity) {
        push(Subject.of(entity));
    }

    public static void push(TileEntity tile) {
        push(Subject.of(tile));
    }

    private static void push(Subject subject) {
        if (current != null) {
            STACK.push(current);
        }
        current = new Frame(subject, nextId++);
    }

    public static void pop() {
        current = STACK.isEmpty() ? null : STACK.pop();
    }

    @Nullable
    public static Subject subject() {
        return current == null ? null : current.subject;
    }

    /**
     * @return an id unique to the entity or block-entity render in progress, or 0 outside one;
     * model animations use it to tell a new render from another pass of the same render
     */
    public static long renderId() {
        return current == null ? 0L : current.id;
    }

    /** Called with every texture bound while a subject is being rendered. */
    static void onBound(ResourceLocation texture) {
        if (current != null) {
            String path = texture.getPath();
            if (!path.startsWith("textures/atlas/")) {
                current.lastTexture = texture;
            }
        }
    }

    /** @return the last non-atlas texture bound for the current subject, or {@code null} */
    @Nullable
    public static ResourceLocation lastTexture() {
        return current == null ? null : current.lastTexture;
    }

    /** Binds a texture returned by {@link #lastTexture()} again, without redirecting it a second time. */
    public static void rebind(ResourceLocation texture) {
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        ITextureObject object = textures.getTexture(texture);
        if (object == null) {
            textures.bindTexture(texture);
            return;
        }
        GlStateManager.bindTexture(object.getGlTextureId());
        if (current != null) {
            current.lastTexture = texture;
        }
    }

    private static final class Frame {
        final Subject subject;
        final long id;
        ResourceLocation lastTexture;

        Frame(Subject subject, long id) {
            this.subject = subject;
            this.id = id;
        }
    }
}
