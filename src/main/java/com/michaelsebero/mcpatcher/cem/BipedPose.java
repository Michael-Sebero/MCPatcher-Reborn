package com.michaelsebero.mcpatcher.cem;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * What a custom biped model's animations change on its vanilla parts, so that the armor drawn over
 * the model can follow. 1.17+ copies the body's pose to the armor; 1.12 poses the armor again from
 * scratch. Only the change is carried over: vanilla poses some armor parts slightly differently
 * from the body, such as the legs of an armor stand.
 */
final class BipedPose {

    private static final int VALUES = 12;

    private final ModelRenderer[] parts;
    private final float[][] vanilla;
    private final float[][] change;

    BipedPose(ModelBiped model) {
        parts = partsOf(model);
        vanilla = new float[parts.length][VALUES];
        change = new float[parts.length][VALUES];
    }

    /** The helmet's outer layer follows the head, not the hat layer of the skin. */
    private static ModelRenderer[] partsOf(ModelBiped model) {
        return new ModelRenderer[]{model.bipedHead, model.bipedBody, model.bipedRightArm, model.bipedLeftArm,
                model.bipedRightLeg, model.bipedLeftLeg};
    }

    /** Called with the vanilla pose set, before the animations run. */
    void capture() {
        for (int i = 0; i < parts.length; i++) {
            read(parts[i], vanilla[i]);
        }
    }

    /** Called after the animations ran. */
    void measure() {
        for (int i = 0; i < parts.length; i++) {
            read(parts[i], change[i]);
            for (int v = 0; v < VALUES; v++) {
                change[i][v] -= vanilla[i][v];
            }
        }
    }

    void clear() {
        for (float[] values : change) {
            Arrays.fill(values, 0.0F);
        }
    }

    /** @return a pose hook that adds the current change to the parts of {@code armor} */
    Consumer<Entity> follower(ModelBiped armor) {
        ModelRenderer[] targets = partsOf(armor);
        return entity -> {
            for (int i = 0; i < targets.length; i++) {
                add(change[i], targets[i]);
            }
            add(change[0], armor.bipedHeadwear);
        };
    }

    private static void read(ModelRenderer part, float[] out) {
        out[0] = part.rotationPointX;
        out[1] = part.rotationPointY;
        out[2] = part.rotationPointZ;
        out[3] = part.rotateAngleX;
        out[4] = part.rotateAngleY;
        out[5] = part.rotateAngleZ;
        out[6] = part.offsetX;
        out[7] = part.offsetY;
        out[8] = part.offsetZ;
        AnimatedPart scaled = AnimatedPart.of(part);
        for (int axis = 0; axis < 3; axis++) {
            out[9 + axis] = scaled.mcpatcher$getScale(axis);
        }
    }

    private static void add(float[] change, ModelRenderer part) {
        part.rotationPointX += change[0];
        part.rotationPointY += change[1];
        part.rotationPointZ += change[2];
        part.rotateAngleX += change[3];
        part.rotateAngleY += change[4];
        part.rotateAngleZ += change[5];
        part.offsetX += change[6];
        part.offsetY += change[7];
        part.offsetZ += change[8];
        AnimatedPart scaled = AnimatedPart.of(part);
        for (int axis = 0; axis < 3; axis++) {
            scaled.mcpatcher$setScale(axis, scaled.mcpatcher$getScale(axis) + change[9 + axis]);
        }
    }
}
