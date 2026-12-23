package com.michaelsebero.mcpatcher.cem;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderManager;

import java.util.List;
import java.util.function.Supplier;

/**
 * Everything needed to customise one vanilla model (spec 8.2): target class, default shadow,
 * model factory, part lookup, renderer factory and how to install the model into the renderer.
 */
public final class ModelAdapter {

    public enum Kind {
        ENTITY,
        BLOCK_ENTITY,
        /** Main model of one of the two player renderers, which are modified in place. */
        PLAYER,
        /** Armor model of a biped's renderer, which is modified in place. */
        ARMOR
    }

    /** Creates a fresh vanilla renderer. Block-entity renderers ignore the render manager. */
    @FunctionalInterface
    public interface RendererFactory {
        Object create(RenderManager renderManager, ModelBase model);
    }

    /** Puts the customised model into a renderer. */
    @FunctionalInterface
    public interface ModelInstaller {
        /** @return {@code false} if the model could not be installed (missing member) */
        boolean install(Object renderer, ModelBase model);
    }

    private final String name;
    private final Kind kind;
    private final Class<?> targetClass;
    private final float defaultShadowSize;
    private final Supplier<? extends ModelBase> modelFactory;
    private final PartTable parts;
    private final RendererFactory rendererFactory;
    private final ModelInstaller installer;
    private final List<String> fileNames;
    private final java.util.Map<String, String> textureHints;
    @javax.annotation.Nullable
    private final java.util.function.BiConsumer<ModelBase, net.minecraft.entity.Entity> poseHook;
    @javax.annotation.Nullable
    private final String skinType;

    ModelAdapter(String name, Kind kind, Class<?> targetClass, float defaultShadowSize,
                 Supplier<? extends ModelBase> modelFactory, PartTable parts,
                 RendererFactory rendererFactory, ModelInstaller installer, List<String> aliases,
                 java.util.Map<String, String> textureHints,
                 @javax.annotation.Nullable java.util.function.BiConsumer<ModelBase, net.minecraft.entity.Entity> poseHook,
                 @javax.annotation.Nullable String skinType) {
        this.skinType = skinType;
        List<String> names = new java.util.ArrayList<>();
        names.add(name);
        names.addAll(aliases);
        this.fileNames = java.util.Collections.unmodifiableList(names);
        this.poseHook = poseHook;
        this.textureHints = textureHints;
        this.name = name;
        this.kind = kind;
        this.targetClass = targetClass;
        this.defaultShadowSize = defaultShadowSize;
        this.modelFactory = modelFactory;
        this.parts = parts;
        this.rendererFactory = rendererFactory;
        this.installer = installer;
    }

    /** The {@code .jem} base name, e.g. {@code pig}. */
    public String getName() {
        return name;
    }

    /** The {@code .jem} base names to look for, in order: the name, then newer names of the entity. */
    public List<String> getFileNames() {
        return fileNames;
    }

    /**
     * The texture a file loaded under {@code fileName} uses when it names none: a newer model
     * maps a newer texture layout, which a pack for that version ships under the newer path.
     */
    @javax.annotation.Nullable
    public String getTextureHint(String fileName) {
        return textureHints.get(fileName);
    }

    /** Parts whose vanilla geometry goes with {@code partName}'s (see {@link PartTable#addLinked}). */
    public List<String> getLinkedParts(String partName) {
        return parts.linked(partName);
    }

    /**
     * Sets the part state that 1.17+ models set while posing and 1.12 models do not, such as a
     * horse's saddle visibility; called before the animations run.
     */
    @javax.annotation.Nullable
    public java.util.function.BiConsumer<ModelBase, net.minecraft.entity.Entity> getPoseHook() {
        return poseHook;
    }

    /** {@code false} for block entities, which have no render parameters. */
    public boolean isEntity() {
        return kind != Kind.BLOCK_ENTITY;
    }

    public boolean isPlayer() {
        return kind == Kind.PLAYER;
    }

    public boolean isArmor() {
        return kind == Kind.ARMOR;
    }

    /** @return {@code true} if the model goes into a new renderer, {@code false} if into the existing one */
    public boolean replacesRenderer() {
        return kind == Kind.ENTITY || kind == Kind.BLOCK_ENTITY;
    }

    /** @return {@code true} for a renderer's main model, {@code false} for the model of a layer */
    public boolean isMainModel() {
        return installer == Installers.MAIN;
    }

    /** The key in {@code RenderManager.getSkinMap()} for players and their armor, else {@code null}. */
    @javax.annotation.Nullable
    public String getSkinType() {
        return skinType;
    }

    /** Entity or block-entity class whose renderer is replaced. */
    public Class<?> getTargetClass() {
        return targetClass;
    }

    public float getDefaultShadowSize() {
        return defaultShadowSize;
    }

    public ModelBase createModel() {
        return modelFactory.get();
    }

    /** @return the named part of {@code model}, or {@code null} if not found */
    public ModelRenderer getPart(ModelBase model, String partName) {
        return parts.find(model, partName);
    }

    public List<String> getPartNames(ModelBase model) {
        return parts.names(model);
    }

    public Object createRenderer(RenderManager renderManager, ModelBase model) {
        return rendererFactory.create(renderManager, model);
    }

    public boolean installModel(Object renderer, ModelBase model) {
        return installer.install(renderer, model);
    }
}
