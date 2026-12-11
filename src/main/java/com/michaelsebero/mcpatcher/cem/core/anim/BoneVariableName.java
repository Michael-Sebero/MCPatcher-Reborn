package com.michaelsebero.mcpatcher.cem.core.anim;

/** A parsed {@code <boneRef>.<attr>} name (spec 6.1). */
public final class BoneVariableName {

    private final String boneReference;
    private final BoneAttribute attribute;

    private BoneVariableName(String boneReference, BoneAttribute attribute) {
        this.boneReference = boneReference;
        this.attribute = attribute;
    }

    /**
     * @return the parsed name, or {@code null} if {@code name} is not of the form
     * {@code <boneRef>.<attr>} with exactly one dot and a known attribute
     */
    public static BoneVariableName parse(String name) {
        int dot = name.indexOf('.');
        if (dot <= 0 || dot != name.lastIndexOf('.') || dot == name.length() - 1) {
            return null;
        }
        BoneAttribute attribute = BoneAttribute.byKey(name.substring(dot + 1));
        if (attribute == null) {
            return null;
        }
        return new BoneVariableName(name.substring(0, dot), attribute);
    }

    public String getBoneReference() {
        return boneReference;
    }

    public BoneAttribute getAttribute() {
        return attribute;
    }
}
