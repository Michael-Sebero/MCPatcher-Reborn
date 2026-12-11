package com.michaelsebero.mcpatcher.cem.core.anim;

/**
 * Supplies entity state variables and render parameters at evaluation time. The Forge layer
 * reads them from the current render context; tests provide fixed values.
 */
public interface EntityDataSource {

    float getEntityVariable(EntityVariable variable);

    float getRenderParameter(RenderParameter parameter);

    /**
     * @return the object {@code var.*} values belong to right now (the entity being drawn), or
     * {@code null} to share one set of values
     */
    default Object variableScope() {
        return null;
    }
}
