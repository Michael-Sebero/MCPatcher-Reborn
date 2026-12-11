package com.michaelsebero.mcpatcher.cem.core;

import com.michaelsebero.mcpatcher.cem.core.anim.BoneAttribute;
import com.michaelsebero.mcpatcher.cem.core.anim.BoneNode;
import com.michaelsebero.mcpatcher.cem.core.expr.MutableFloatVariable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Neutral in-memory bone used to test reference resolution and animation binding. */
final class TestBone implements BoneNode {

    final String id;
    final String label;
    final boolean scalable;
    final float[] values = new float[BoneAttribute.values().length];
    final List<TestBone> children = new ArrayList<>();

    private TestBone(String id, String label, boolean scalable) {
        this.id = id;
        this.label = label;
        this.scalable = scalable;
        if (scalable) {
            values[BoneAttribute.SX.ordinal()] = 1F;
            values[BoneAttribute.SY.ordinal()] = 1F;
            values[BoneAttribute.SZ.ordinal()] = 1F;
        }
    }

    static TestBone custom(String id, TestBone... children) {
        TestBone bone = new TestBone(id, id, true);
        bone.children.addAll(Arrays.asList(children));
        return bone;
    }

    static TestBone vanilla(String label, TestBone... children) {
        TestBone bone = new TestBone(null, label, false);
        bone.children.addAll(Arrays.asList(children));
        return bone;
    }

    float get(BoneAttribute attribute) {
        return values[attribute.ordinal()];
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public List<? extends BoneNode> getChildren() {
        return children;
    }

    @Override
    public boolean hasScale() {
        return scalable;
    }

    @Override
    public MutableFloatVariable getVariable(BoneAttribute attribute) {
        int index = attribute.ordinal();
        return new MutableFloatVariable() {
            @Override
            public float get() {
                return values[index];
            }

            @Override
            public void set(float value) {
                values[index] = value;
            }
        };
    }

    @Override
    public String toString() {
        return label;
    }
}
