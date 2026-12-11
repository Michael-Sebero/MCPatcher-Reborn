package com.michaelsebero.mcpatcher.cem.core.jem;

import java.util.Collections;
import java.util.List;

/** A fully pre-processed model entry of a {@code .jem} file (spec 4.1). */
public final class ModelEntry {

    private final String part;
    private final boolean attach;
    private final BoneSpec bone;
    private final List<AssignmentSource> assignments;

    public ModelEntry(String part, boolean attach, BoneSpec bone, List<AssignmentSource> assignments) {
        this.part = part;
        this.attach = attach;
        this.bone = bone;
        this.assignments = Collections.unmodifiableList(assignments);
    }

    /** Name of the vanilla part this entry targets. */
    public String getPart() {
        return part;
    }

    /** {@code true} = add to the vanilla part; {@code false} = replace its geometry. */
    public boolean isAttach() {
        return attach;
    }

    /** The entry's top bone. Its id is the entry's {@code id}. */
    public BoneSpec getBone() {
        return bone;
    }

    /** Animation assignments in file order. */
    public List<AssignmentSource> getAssignments() {
        return assignments;
    }
}
