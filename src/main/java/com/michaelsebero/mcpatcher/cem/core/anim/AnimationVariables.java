package com.michaelsebero.mcpatcher.cem.core.anim;

import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;

import com.michaelsebero.mcpatcher.cem.core.expr.FloatVariable;
import com.michaelsebero.mcpatcher.cem.core.expr.VariableResolver;

/**
 * Variable lookup for one model entry (spec 7.4): bone variable, then entity state variable,
 * then render parameter (entity adapters only).
 */
public final class AnimationVariables implements VariableResolver {

    private static final FloatVariable ONE = () -> 1.0F;

    private final BoneResolver bones;
    private final BoneNode thisBone;
    private final BoneNode partBone;
    private final EntityDataSource data;
    private final boolean renderParameters;
    private final VariableStore modelVariables;

    public AnimationVariables(BoneResolver bones, BoneNode thisBone, BoneNode partBone,
                              EntityDataSource data, boolean renderParameters) {
        this(bones, thisBone, partBone, data, renderParameters, new VariableStore(data::variableScope));
    }

    /** @param modelVariables the {@code var.*}, {@code varb.*} and {@code render.*} values of the model */
    public AnimationVariables(BoneResolver bones, BoneNode thisBone, BoneNode partBone,
                              EntityDataSource data, boolean renderParameters, VariableStore modelVariables) {
        this.modelVariables = modelVariables;
        this.bones = bones;
        this.thisBone = thisBone;
        this.partBone = partBone;
        this.data = data;
        this.renderParameters = renderParameters;
    }

    /**
     * @return the stored variable {@code name} refers to ({@code var.x}, {@code varb.x},
     * {@code global_var.x}, {@code global_varb.x}, {@code render.x}), or {@code null} if it is not
     * one; these are both readable and assignable
     */
    public MutableFloatVariable resolveStored(String name) {
        int dot = name.indexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            return null;
        }
        String prefix = name.substring(0, dot);
        switch (prefix) {
            case "var":
            case "varb":
            case "render":
                return modelVariables.get(name);
            case "global_var":
            case "global_varb":
                return VariableStore.global().get(name);
            default:
                return null;
        }
    }

    @Override
    public FloatVariable resolve(String name) {
        MutableFloatVariable stored = resolveStored(name);
        if (stored != null) {
            return stored;
        }
        BoneVariableName boneVariable = BoneVariableName.parse(name);
        if (boneVariable != null) {
            BoneNode bone = bones.resolve(boneVariable.getBoneReference(), thisBone, partBone);
            if (bone != null) {
                return read(bone, boneVariable.getAttribute());
            }
        }
        EntityVariable entityVariable = EntityVariable.byName(name);
        if (entityVariable != null) {
            return () -> data.getEntityVariable(entityVariable);
        }
        if (renderParameters) {
            RenderParameter parameter = RenderParameter.byName(name);
            if (parameter != null) {
                return () -> data.getRenderParameter(parameter);
            }
        }
        return null;
    }

    /** Reading the scale of a bone without scale (vanilla part) yields 1. */
    private static FloatVariable read(BoneNode bone, BoneAttribute attribute) {
        if (attribute.isScale() && !bone.hasScale()) {
            return ONE;
        }
        return bone.getVariable(attribute);
    }
}
