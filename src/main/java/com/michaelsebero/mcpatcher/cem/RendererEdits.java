package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Field changes made on renderers and layers, undone on the next reload. Needed for renderers that
 * are modified in place instead of being replaced: the player renderers, which other mods add
 * layers to, and any renderer whose armor models are custom.
 */
final class RendererEdits {

    private final Deque<Runnable> undo = new ArrayDeque<>();

    /** @return {@code true} if the value was written */
    boolean set(FieldRef field, Object target, Object value) {
        Object previous = field.get(target);
        if (!field.set(target, value)) {
            return false;
        }
        undo.push(() -> field.set(target, previous));
        return true;
    }

    void undoAll() {
        while (!undo.isEmpty()) {
            undo.pop().run();
        }
    }
}
