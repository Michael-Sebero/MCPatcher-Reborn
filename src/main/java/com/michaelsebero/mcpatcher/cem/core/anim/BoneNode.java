package com.michaelsebero.mcpatcher.cem.core.anim;

import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;

import java.util.List;

/**
 * Abstract view of a bone (custom bone or vanilla part) used for reference resolution and
 * variable binding. Only called at load time.
 */
public interface BoneNode {

    /** @return the bone id, or {@code null} for vanilla parts */
    String getId();

    /** @return the child bones in render order */
    List<? extends BoneNode> getChildren();

    /** @return {@code true} if the bone supports the scale attributes */
    boolean hasScale();

    /**
     * @return a live read/write view of the attribute. Never called for scale attributes when
     * {@link #hasScale()} is {@code false}.
     */
    MutableFloatVariable getVariable(BoneAttribute attribute);
}
