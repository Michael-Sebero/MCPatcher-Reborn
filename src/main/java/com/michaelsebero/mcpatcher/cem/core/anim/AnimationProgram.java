package com.michaelsebero.mcpatcher.cem.core.anim;

import java.util.List;

/** Ordered list of assignments of one custom top bone; run before every draw of that bone. */
public final class AnimationProgram {

    private final Assignment[] assignments;

    public AnimationProgram(List<Assignment> assignments) {
        this.assignments = assignments.toArray(new Assignment[0]);
    }

    public int size() {
        return assignments.length;
    }

    /** Runs the program and writes every assigned value for debugging. */
    public void trace(StringBuilder out) {
        for (Assignment assignment : assignments) {
            assignment.trace(out);
        }
    }

    public void run() {
        for (Assignment assignment : assignments) {
            assignment.run();
        }
    }
}
