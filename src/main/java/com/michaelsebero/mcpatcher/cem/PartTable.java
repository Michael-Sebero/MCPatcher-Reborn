package com.michaelsebero.mcpatcher.cem;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.WeakHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Maps JEM part names to the {@link ModelRenderer}s of a model. Indexed parts are written
 * {@code prefixN} with N &ge; 1 selecting element N-1 of an array field (spec 9).
 */
final class PartTable {

    /** The part every model has in OptiFine 1.17+: the parent of all others. */
    static final String ROOT = "root";

    private final Map<String, Function<ModelBase, ModelRenderer>> parts = new LinkedHashMap<>();
    private final Map<String, Function<ModelBase, ModelRenderer[]>> indexedParts = new LinkedHashMap<>();
    private final Map<String, VirtualPart> virtualParts = new LinkedHashMap<>();
    private final Map<String, List<String>> linkedParts = new LinkedHashMap<>();
    private final Map<ModelBase, Map<String, ModelRenderer>> createdParts =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * A part that newer versions of the model have and 1.12 does not, such as {@code root} or a
     * villager's {@code headwear}. It is created empty, with the newer version's pose, as a child
     * of {@code parent} ({@code null}: not attached; drawn by {@link ModelAnimator}).
     */
    private static final class VirtualPart {
        final String parent;
        final float rx;
        final float ry;
        final float rz;

        VirtualPart(String parent, float rx, float ry, float rz) {
            this.parent = parent;
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
        }
    }

    PartTable() {
        virtualParts.put(ROOT, new VirtualPart(null, 0.0F, 0.0F, 0.0F));
    }

    void addVirtual(String name, String parent, float rx, float ry, float rz) {
        virtualParts.put(name, new VirtualPart(parent, rx, ry, rz));
    }

    void add(String name, Function<ModelBase, ModelRenderer> getter) {
        parts.put(name, getter);
    }

    /** {@code name} is another name of the existing part {@code target}. */
    void addAlias(String name, String target) {
        Function<ModelBase, ModelRenderer> getter = parts.get(target);
        if (getter == null) {
            throw new IllegalArgumentException("Unknown part " + target);
        }
        parts.put(name, getter);
    }

    /**
     * When a file replaces {@code name} without attaching to it, the vanilla geometry of the
     * {@code linked} parts goes too, unless the file addresses them itself. 1.12 splits some
     * parts that are single parts in 1.17+, such as a horse's leg, shin and hoof.
     */
    void addLinked(String name, String... linked) {
        linkedParts.put(name, java.util.Arrays.asList(linked));
    }

    List<String> linked(String name) {
        List<String> linked = linkedParts.get(name);
        return linked != null ? linked : Collections.emptyList();
    }

    void addIndexed(String prefix, Function<ModelBase, ModelRenderer[]> getter) {
        indexedParts.put(prefix, getter);
    }

    /** @return the part, or {@code null} if the name is unknown or out of range */
    ModelRenderer find(ModelBase model, String name) {
        Function<ModelBase, ModelRenderer> getter = parts.get(name);
        if (getter != null) {
            return getter.apply(model);
        }
        if (virtualParts.containsKey(name)) {
            return virtual(model, name);
        }
        for (Map.Entry<String, Function<ModelBase, ModelRenderer[]>> indexed : indexedParts.entrySet()) {
            String prefix = indexed.getKey();
            if (name.length() > prefix.length() && name.startsWith(prefix)) {
                int index = parseIndex(name.substring(prefix.length()));
                ModelRenderer[] array = indexed.getValue().apply(model);
                if (index >= 1 && array != null && index <= array.length) {
                    return array[index - 1];
                }
            }
        }
        return null;
    }

    /** @return every part name that resolves to a part on {@code model}, one per indexed element */
    List<String> names(ModelBase model) {
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, Function<ModelBase, ModelRenderer>> part : parts.entrySet()) {
            if (part.getValue().apply(model) != null) {
                names.add(part.getKey());
            }
        }
        for (Map.Entry<String, Function<ModelBase, ModelRenderer[]>> indexed : indexedParts.entrySet()) {
            ModelRenderer[] array = indexed.getValue().apply(model);
            for (int i = 0; array != null && i < array.length; i++) {
                names.add(indexed.getKey() + (i + 1));
            }
        }
        for (String name : virtualParts.keySet()) {
            if (!parts.containsKey(name) && virtual(model, name) != null) {
                names.add(name);
            }
        }
        return names;
    }

    private ModelRenderer virtual(ModelBase model, String name) {
        Map<String, ModelRenderer> created = createdParts.computeIfAbsent(model, m -> new LinkedHashMap<>());
        ModelRenderer existing = created.get(name);
        if (existing != null) {
            return existing;
        }
        VirtualPart spec = virtualParts.get(name);
        ModelRenderer parent = null;
        if (spec.parent != null) {
            parent = find(model, spec.parent);
            if (parent == null) {
                return null;
            }
        }
        ModelRenderer part = new ModelRenderer(model, name);
        // keep it out of the model's box list: arrows pick their spot from that list's boxes
        model.boxList.remove(part);
        part.rotateAngleX = spec.rx;
        part.rotateAngleY = spec.ry;
        part.rotateAngleZ = spec.rz;
        if (parent != null) {
            parent.addChild(part);
        }
        created.put(name, part);
        return part;
    }

    /** @return the decimal value of {@code digits}, or -1 if it is not a plain positive integer */
    private static int parseIndex(String digits) {
        if (digits.isEmpty() || digits.length() > 9) {
            return -1;
        }
        int value = 0;
        for (int i = 0; i < digits.length(); i++) {
            char c = digits.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
            value = value * 10 + (c - '0');
        }
        return value;
    }
}
