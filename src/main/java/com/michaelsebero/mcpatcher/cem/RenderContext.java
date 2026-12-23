package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.render.RenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The living entity currently being rendered, its renderer and the partial tick (spec 8.3).
 * Accessed only from the client render thread.
 */
public final class RenderContext {

    private static EntityLivingBase entity;
    private static RenderLivingBase<?> renderer;
    private static float partialTicks;
    private static long lastFrameNanos;
    private static float frameTime = 1.0F / 60.0F;
    private static int frameCounter;
    private static boolean hand;

    private RenderContext() {
    }

    /** @return the entity being rendered, or {@code null} outside a living-entity render */
    public static EntityLivingBase getEntity() {
        return entity;
    }

    public static RenderLivingBase<?> getRenderer() {
        return renderer;
    }

    public static float getPartialTicks() {
        return partialTicks;
    }

    /** @return seconds since the previous frame; never 0, since packs divide by it */
    public static float getFrameTime() {
        return frameTime;
    }

    /** @return the index of the current frame, from 0 to 720719 */
    public static int getFrameCounter() {
        return frameCounter;
    }

    static void begin(EntityLivingBase currentEntity, RenderLivingBase<?> currentRenderer, float currentPartialTicks) {
        entity = currentEntity;
        renderer = currentRenderer;
        partialTicks = currentPartialTicks;
    }

    static void end() {
        entity = null;
        renderer = null;
        partialTicks = 0.0F;
    }

    /** @return {@code true} while the first-person arm is drawn */
    public static boolean isFirstPersonHand() {
        return hand;
    }

    /** The first-person arm is drawn by {@link RenderPlayer} outside an entity render. */
    public static void beginHand(EntityLivingBase player, RenderPlayer playerRenderer) {
        RenderState.push(player);
        begin(player, playerRenderer, Minecraft.getMinecraft().getRenderPartialTicks());
        hand = true;
    }

    public static void endHand() {
        hand = false;
        end();
        RenderState.pop();
    }

    /** Forge event subscriber that maintains the context. */
    public static final class EventHandler {

        /** Lowest priority and not receiving cancelled events: only renders that really happen. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void onRenderLivingPre(RenderLivingEvent.Pre<?> event) {
            begin(event.getEntity(), event.getRenderer(), event.getPartialRenderTick());
            // players were reset before their skin layers were shown or hidden (MixinRenderPlayer)
            if (!(event.getRenderer() instanceof RenderPlayer)) {
                ModelAnimator.resetPoses(event.getRenderer());
            }
        }

        @SubscribeEvent
        public void onRenderTick(TickEvent.RenderTickEvent event) {
            if (event.phase != TickEvent.Phase.START) {
                return;
            }
            long now = System.nanoTime();
            if (lastFrameNanos != 0L) {
                float seconds = (now - lastFrameNanos) / 1.0E9F;
                frameTime = Math.max(1.0E-9F, Math.min(seconds, 1.0F));
            }
            lastFrameNanos = now;
            frameCounter = (frameCounter + 1) % 720720;
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public void onRenderLivingPost(RenderLivingEvent.Post<?> event) {
            end();
        }
    }
}
