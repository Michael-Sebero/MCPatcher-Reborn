package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.jem.BoneSpec;
import com.michaelsebero.mcpatcher.cem.core.jem.BoxSpec;
import com.michaelsebero.mcpatcher.cem.core.jem.JemFile;
import net.minecraft.client.model.ModelBase;

/** Builds {@link CustomBone} trees from neutral {@link BoneSpec}s. */
final class BoneFactory {

    private BoneFactory() {
    }

    /** Per-file model whose texture size drives the UV mapping of all custom boxes of that file. */
    static ModelBase textureModel(JemFile file) {
        ModelBase model = new ModelBase() {
        };
        if (file.hasTextureSize()) {
            model.textureWidth = file.getTextureWidth();
            model.textureHeight = file.getTextureHeight();
        }
        return model;
    }

    static CustomBone build(BoneSpec spec, ModelBase textureModel) {
        CustomBone bone = new CustomBone(textureModel, spec.getId());
        bone.mirror = spec.isMirrorTexture();
        bone.setRotationPoint(spec.getPivotX(), spec.getPivotY(), spec.getPivotZ());
        bone.rotateAngleX = spec.getRotationX();
        bone.rotateAngleY = spec.getRotationY();
        bone.rotateAngleZ = spec.getRotationZ();
        bone.setScale(spec.getScale());
        for (BoxSpec box : spec.getBoxes()) {
            bone.cubeList.add(new CemBox(bone, box.getTextureU(), box.getTextureV(),
                    box.getX(), box.getY(), box.getZ(), box.getWidth(), box.getHeight(), box.getDepth(),
                    box.getSizeAdd(), bone.mirror, box.getFaceUvs()));
        }
        for (BoneSpec child : spec.getChildren()) {
            bone.addChild(build(child, textureModel));
        }
        return bone;
    }
}
