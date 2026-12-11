package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.anim.BoneAttribute;
import com.michaelsebero.mcpatcher.cem.core.anim.BoneNode;
import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;
import net.minecraft.client.model.ModelRenderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Load-time {@link BoneNode} view of a vanilla part or a {@link CustomBone}. */
final class ModelRendererNode implements BoneNode {

    private final ModelRenderer renderer;

    ModelRendererNode(ModelRenderer renderer) {
        this.renderer = renderer;
    }

    @Override
    public String getId() {
        return renderer instanceof CustomBone ? ((CustomBone) renderer).getBoneId() : null;
    }

    @Override
    public List<? extends BoneNode> getChildren() {
        if (renderer.childModels == null || renderer.childModels.isEmpty()) {
            return Collections.emptyList();
        }
        List<ModelRendererNode> children = new ArrayList<>(renderer.childModels.size());
        for (ModelRenderer child : renderer.childModels) {
            children.add(new ModelRendererNode(child));
        }
        return children;
    }

    @Override
    public boolean hasScale() {
        // every part can be scaled, as in OptiFine
        return true;
    }

    @Override
    public MutableFloatVariable getVariable(BoneAttribute attribute) {
        return new PartVariable(renderer, attribute);
    }

    /** Live view of one attribute; a switch on the attribute is all the per-frame work. */
    private static final class PartVariable implements MutableFloatVariable {
        private final ModelRenderer part;
        private final AnimatedPart scaled;
        private final BoneAttribute attribute;

        PartVariable(ModelRenderer part, BoneAttribute attribute) {
            this.part = part;
            this.scaled = AnimatedPart.of(part);
            this.attribute = attribute;
        }

        @Override
        public float get() {
            switch (attribute) {
                case TX:
                    return part.rotationPointX;
                case TY:
                    return part.rotationPointY;
                case TZ:
                    return part.rotationPointZ;
                case RX:
                    return part.rotateAngleX;
                case RY:
                    return part.rotateAngleY;
                case RZ:
                    return part.rotateAngleZ;
                case OX:
                    return part.offsetX;
                case OY:
                    return part.offsetY;
                case OZ:
                    return part.offsetZ;
                case SX:
                    return scaled.mcpatcher$getScale(0);
                case SY:
                    return scaled.mcpatcher$getScale(1);
                case SZ:
                    return scaled.mcpatcher$getScale(2);
                case VISIBLE:
                    return part.showModel ? 1.0F : 0.0F;
                case VISIBLE_BOXES:
                    return scaled.mcpatcher$areBoxesVisible() ? 1.0F : 0.0F;
                default:
                    return 0.0F;
            }
        }

        @Override
        public void set(float value) {
            switch (attribute) {
                case TX:
                    part.rotationPointX = value;
                    break;
                case TY:
                    part.rotationPointY = value;
                    break;
                case TZ:
                    part.rotationPointZ = value;
                    break;
                case RX:
                    part.rotateAngleX = value;
                    break;
                case RY:
                    part.rotateAngleY = value;
                    break;
                case RZ:
                    part.rotateAngleZ = value;
                    break;
                case OX:
                    part.offsetX = value;
                    break;
                case OY:
                    part.offsetY = value;
                    break;
                case OZ:
                    part.offsetZ = value;
                    break;
                case SX:
                    scaled.mcpatcher$setScale(0, value);
                    break;
                case SY:
                    scaled.mcpatcher$setScale(1, value);
                    break;
                case SZ:
                    scaled.mcpatcher$setScale(2, value);
                    break;
                case VISIBLE:
                    part.showModel = value != 0.0F;
                    break;
                case VISIBLE_BOXES:
                    scaled.mcpatcher$setBoxesVisible(value != 0.0F);
                    break;
                default:
                    break;
            }
        }
    }
}
