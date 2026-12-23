package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.anim.AnimationProgram;
import com.michaelsebero.mcpatcher.random.RandomProperties;
import com.michaelsebero.mcpatcher.random.RandomRule;
import com.michaelsebero.mcpatcher.random.Subject;
import com.michaelsebero.mcpatcher.render.RenderState;
import net.minecraft.entity.Entity;
import net.minecraft.client.model.ModelRenderer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Poses and animates one custom model, once per draw, before any of its parts is drawn.
 * <p>
 * A 1.12 model's {@code render} first poses the vanilla parts and then draws them, so the first
 * part to start drawing marks the point where the vanilla pose is complete. There, in the order
 * of OptiFine 1.17+ and Entity Model Features:
 * <ol>
 * <li>the model's animations run, in file order;</li>
 * <li>the custom bones attached to {@code root}, which 1.12 models lack, are drawn.</li>
 * </ol>
 * Layers draw the model again after re-posing it, so this runs on every draw that starts with
 * the same first part.
 * <p>
 * Before that, when the renderer that owns the model starts drawing an entity, every vanilla part
 * goes back to its default pose ({@link #resetPoses}), ahead of the vanilla animation: 1.17+
 * models reset their pose each frame, while 1.12 models only overwrite what they animate, so
 * values written by last frame's animations would otherwise leak into this one.
 */
public final class ModelAnimator {

    /** Animators by the renderer that draws their model (main model and layer models). */
    private static final Map<Object, List<ModelAnimator>> BY_RENDERER =
            Collections.synchronizedMap(new IdentityHashMap<>());

    private final List<AnimationProgram> programs;
    private final List<Pose> defaults = new ArrayList<>();
    @Nullable
    private final ModelRenderer root;
    private long lastRender = -1L;
    private ModelRenderer firstPart;
    /** Debug: {@code -Dmcpatcher.cemTrace=<file name part>} logs every animated value now and then. */
    private static final String TRACE = System.getProperty("mcpatcher.cemTrace");
    private final boolean traced;
    @Nullable
    private final java.util.function.Consumer<net.minecraft.entity.Entity> poseHook;
    @Nullable
    private final RandomProperties rules;

    /** {@code rule_index} of the model being animated. */
    private static int ruleIndex;
    /** Matched rule per entity and rule set, refreshed every {@link #RULE_REFRESH_TICKS}. */
    private static final Map<Entity, Map<RandomProperties, int[]>> RULE_CACHE = new WeakHashMap<>();
    private static final int RULE_REFRESH_TICKS = 10;
    private int traceCountdown;
    /** Records what the animations change, for the armor; {@code null} if there is none. */
    @Nullable
    private BipedPose recorded;
    private boolean armor;

    /**
     * @param parts every vanilla, virtual and custom part of the model, whose current pose is its
     *              default
     * @param root  the virtual {@code root} part, or {@code null}
     */
    ModelAnimator(Object renderer, List<AnimationProgram> programs,
                  Collection<ModelRenderer> parts, @Nullable ModelRenderer root, String file,
                  @Nullable java.util.function.Consumer<net.minecraft.entity.Entity> poseHook,
                  @Nullable RandomProperties rules) {
        this.poseHook = poseHook;
        this.rules = rules;
        this.traced = TRACE != null && file.contains(TRACE);
        BY_RENDERER.computeIfAbsent(renderer, r -> new ArrayList<>()).add(this);
        this.programs = programs;
        this.root = root;
        for (ModelRenderer part : parts) {
            defaults.add(new Pose(part));
        }
    }

    void record(BipedPose pose) {
        recorded = pose;
    }

    /** Marks an armor model: its pose starts over every time the model is drawn. */
    void setArmor() {
        armor = true;
    }

    /** Called when a biped model starts drawing, before the vanilla pose is set. */
    public void onModelRender() {
        if (armor) {
            for (Pose pose : defaults) {
                pose.restorePose();
            }
        }
    }

    /** @return the number of the {@code .properties} rule that matches the drawn entity, or 0 */
    public static int currentRuleIndex() {
        return ruleIndex;
    }

    private static int matchRule(Entity entity, RandomProperties rules) {
        Map<RandomProperties, int[]> cached = RULE_CACHE.computeIfAbsent(entity, e -> new IdentityHashMap<>());
        int[] entry = cached.get(rules);
        int tick = entity.ticksExisted;
        if (entry == null || tick - entry[1] >= RULE_REFRESH_TICKS || tick < entry[1]) {
            RandomRule rule = rules.match(Subject.of(entity));
            entry = new int[]{rule == null ? 0 : rule.getIndex(), tick};
            cached.put(rules, entry);
        }
        return entry[0];
    }

    /** Forgets all animators; called before custom models are rebuilt. */
    static void clearAll() {
        BY_RENDERER.clear();
        RULE_CACHE.clear();
    }

    /** Puts every part of the models drawn by {@code renderer} back to its default pose. */
    public static void resetPoses(Object renderer) {
        List<ModelAnimator> animators = BY_RENDERER.get(renderer);
        if (animators != null) {
            for (ModelAnimator animator : animators) {
                if (animator.recorded != null) {
                    animator.recorded.clear();
                }
                for (Pose pose : animator.defaults) {
                    pose.restore();
                }
            }
        }
    }

    /** Called when one of the model's parts starts rendering. */
    public void onPartRender(ModelRenderer part, float scale) {
        long render = RenderState.renderId();
        if (render != lastRender || firstPart == null) {
            lastRender = render;
            firstPart = part;
        } else if (part != firstPart) {
            return;
        }
        Entity entity = RenderContext.getEntity();
        if (poseHook != null && entity != null) {
            poseHook.accept(entity);
        }
        ruleIndex = rules != null && entity != null ? matchRule(entity, rules) : 0;
        // debug: -Dmcpatcher.cemTrace=<file name part> (and -Dmcpatcher.cemTraceSources=true)
        if (traced && --traceCountdown <= 0) {
            traceCountdown = 200;
            StringBuilder out = new StringBuilder("CEM trace: ").append(entity);
            if (entity instanceof net.minecraft.entity.EntityLivingBase) {
                net.minecraft.entity.EntityLivingBase living = (net.minecraft.entity.EntityLivingBase) entity;
                out.append(" alive=").append(living.isEntityAlive()).append(" health=").append(living.getHealth())
                        .append(" onGround=").append(living.onGround);
            }
            for (AnimationProgram program : programs) {
                out.append("\n  ");
                program.trace(out);
            }
            CemLog.LOG.info(out.toString());
            return;
        }
        if (recorded != null) {
            recorded.capture();
        }
        for (AnimationProgram program : programs) {
            program.run();
        }
        if (recorded != null) {
            recorded.measure();
        }
        if (root != null && root.childModels != null && !root.childModels.isEmpty()
                && !RenderContext.isFirstPersonHand()) {
            root.render(scale);
        }
    }

    /** The pose of a part as the model was built. */
    private static final class Pose {
        private final ModelRenderer part;
        private final AnimatedPart scaled;
        private final float x;
        private final float y;
        private final float z;
        private final float rx;
        private final float ry;
        private final float rz;
        private final float ox;
        private final float oy;
        private final float oz;
        private final float sx;
        private final float sy;
        private final float sz;
        private final boolean show;
        private final boolean boxes;

        Pose(ModelRenderer part) {
            this.part = part;
            this.scaled = AnimatedPart.of(part);
            x = part.rotationPointX;
            y = part.rotationPointY;
            z = part.rotationPointZ;
            rx = part.rotateAngleX;
            ry = part.rotateAngleY;
            rz = part.rotateAngleZ;
            ox = part.offsetX;
            oy = part.offsetY;
            oz = part.offsetZ;
            sx = scaled.mcpatcher$getScale(0);
            sy = scaled.mcpatcher$getScale(1);
            sz = scaled.mcpatcher$getScale(2);
            show = part.showModel;
            boxes = scaled.mcpatcher$areBoxesVisible();
        }

        void restore() {
            restorePose();
            part.showModel = show;
        }

        /** Leaves the visibility, which the armor layer sets per slot before drawing. */
        void restorePose() {
            part.rotationPointX = x;
            part.rotationPointY = y;
            part.rotationPointZ = z;
            part.rotateAngleX = rx;
            part.rotateAngleY = ry;
            part.rotateAngleZ = rz;
            part.offsetX = ox;
            part.offsetY = oy;
            part.offsetZ = oz;
            scaled.mcpatcher$setScale(0, sx);
            scaled.mcpatcher$setScale(1, sy);
            scaled.mcpatcher$setScale(2, sz);
            scaled.mcpatcher$setBoxesVisible(boxes);
        }
    }
}
