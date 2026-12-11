package com.michaelsebero.mcpatcher.cem.core.anim;

import java.util.List;

/**
 * Resolves bone references used in animations (spec 6.2). One resolver is shared by all entries
 * of a file; {@code this} and {@code part} are supplied per entry.
 */
public final class BoneResolver {

    public static final String THIS = "this";
    public static final String PART = "part";

    private final PartLookup parts;
    private final List<? extends BoneNode> entryBones;

    /**
     * @param parts      vanilla part lookup of the adapter
     * @param entryBones the top custom bone of every entry of the file, in file order
     */
    public BoneResolver(PartLookup parts, List<? extends BoneNode> entryBones) {
        this.parts = parts;
        this.entryBones = entryBones;
    }

    /** @return the referenced bone, or {@code null} if unresolved */
    public BoneNode resolve(String reference, BoneNode thisBone, BoneNode partBone) {
        if (reference.indexOf(':') < 0) {
            return resolveSimple(reference, thisBone, partBone);
        }
        String[] segments = reference.split(":", -1);
        BoneNode current = resolveSimple(segments[0], thisBone, partBone);
        for (int i = 1; i < segments.length && current != null; i++) {
            current = findDescendant(current, segments[i]);
        }
        return current;
    }

    private BoneNode resolveSimple(String name, BoneNode thisBone, BoneNode partBone) {
        if (name.isEmpty()) {
            return null;
        }
        if (THIS.equals(name)) {
            return thisBone;
        }
        if (PART.equals(name)) {
            return partBone;
        }
        BoneNode part = parts.findPart(name);
        if (part != null) {
            return part;
        }
        for (BoneNode top : entryBones) {
            if (name.equals(top.getId())) {
                return top;
            }
            BoneNode found = findDescendant(top, name);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** Depth-first (pre-order) search below {@code root}, excluding {@code root} itself. */
    public static BoneNode findDescendant(BoneNode root, String id) {
        if (id.isEmpty()) {
            return null;
        }
        for (BoneNode child : root.getChildren()) {
            if (id.equals(child.getId())) {
                return child;
            }
            BoneNode found = findDescendant(child, id);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
