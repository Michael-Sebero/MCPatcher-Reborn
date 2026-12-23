package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.Reflect;
import com.michaelsebero.mcpatcher.cem.core.anim.AnimationCompiler;
import com.michaelsebero.mcpatcher.cem.core.anim.AnimationProgram;
import com.michaelsebero.mcpatcher.cem.core.anim.BoneResolver;
import com.michaelsebero.mcpatcher.cem.core.jem.ContentException;
import com.michaelsebero.mcpatcher.cem.core.jem.JemFile;
import com.michaelsebero.mcpatcher.cem.core.jem.JemLoader;
import com.michaelsebero.mcpatcher.cem.core.jem.ModelEntry;
import com.michaelsebero.mcpatcher.cem.core.jem.ResourceId;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One load pass (spec 3.3 step 2): reads each adapter's {@code .jem}, builds the custom model and
 * prepares the replacement renderers. Adapters sharing a target class share one renderer (3.4).
 */
final class ModelLoadSession {

    static final String JEM_DIRECTORY = "optifine/cem/";

    private static final FieldRef SHADOW_SIZE = new FieldRef(Render.class, "shadowSize", "field_76989_e");

    private final MinecraftResourceReader resources;
    private final JemLoader loader;
    private final RenderManager renderManager;
    private final Map<Class<?>, Object> entityRenderers = new LinkedHashMap<>();
    private final Map<Class<?>, Object> blockRenderers = new LinkedHashMap<>();

    /** Renderers modified in place: the player renderers and those with custom armor. */
    private final Set<Object> editedRenderers = Collections.newSetFromMap(new IdentityHashMap<>());
    /** The renderers in use before this load, by entity class. */
    private final Map<Class<?>, Object> originalRenderers;
    /** By renderer: the animated pose of its custom biped model, which the armor follows. */
    private final Map<Object, BipedPose> bipedPoses = new IdentityHashMap<>();

    ModelLoadSession(MinecraftResourceReader resources, RenderManager renderManager,
                     Map<Class<?>, Object> originalRenderers) {
        this.originalRenderers = originalRenderers;
        this.resources = resources;
        this.loader = new JemLoader(resources, CemLog.CONTENT);
        this.renderManager = renderManager;
    }

    /** Replacement entity renderers by entity class. */
    Map<Class<?>, Object> getEntityRenderers() {
        return entityRenderers;
    }

    /** Replacement block-entity renderers by block-entity class. */
    Map<Class<?>, Object> getBlockRenderers() {
        return blockRenderers;
    }

    /** Existing renderers that got a custom model. */
    Set<Object> getEditedRenderers() {
        return editedRenderers;
    }

    /** The {@code .properties} rules of the file being built, or {@code null}. */
    private com.michaelsebero.mcpatcher.random.RandomProperties rules;

    /**
     * Reads {@code <name>.properties}. Its rules set {@code rule_index}; the models they select
     * other than 1 (alternative {@code <name>N.jem} models) are not supported.
     */
    private com.michaelsebero.mcpatcher.random.RandomProperties loadRules(String name) {
        ResourceId location = new ResourceId(ResourceId.DEFAULT_NAMESPACE, JEM_DIRECTORY + name + ".properties");
        String file = location.toString();
        try {
            String text = resources.read(location);
            if (text == null) {
                return null;
            }
            java.util.Properties properties = new java.util.Properties();
            properties.load(new java.io.StringReader(text));
            com.michaelsebero.mcpatcher.random.RandomProperties parsed =
                    com.michaelsebero.mcpatcher.random.RandomProperties.parse(properties,
                            com.michaelsebero.mcpatcher.random.RandomProperties.MODEL_KEYS, file);
            for (com.michaelsebero.mcpatcher.random.RandomRule rule : parsed.getRules()) {
                for (int variant : rule.getVariants()) {
                    if (variant != 1) {
                        CemLog.CONTENT.warn(file, "Alternative models are not supported; rule "
                                + rule.getIndex() + " keeps the base model and only sets rule_index");
                        return parsed;
                    }
                }
            }
            return parsed.getRules().isEmpty() ? null : parsed;
        } catch (java.io.IOException e) {
            CemLog.CONTENT.warn(file, "Cannot read: " + e.getMessage());
            return null;
        }
    }

    void load(ModelAdapter adapter) {
        // the first name with a file wins: the 1.12 name, then newer names of the same entity
        for (String name : adapter.getFileNames()) {
            ResourceId location = new ResourceId(ResourceId.DEFAULT_NAMESPACE, JEM_DIRECTORY + name + ".jem");
            String file = location.toString();
            try {
                JemFile jem = loader.load(location);
                if (jem != null) {
                    rules = loadRules(name);
                    build(adapter, jem, file, adapter.getTextureHint(name));
                    return;
                }
            } catch (ContentException e) {
                CemLog.CONTENT.warn(file, e.getMessage());
                return;
            } catch (RuntimeException e) {
                CemLog.LOG.warn("{}: failed to build the custom model", file, e);
                return;
            }
        }
        if (adapter.isArmor()) {
            followBody(adapter);
        }
    }

    /** Vanilla armor over an animated custom model: a vanilla model that follows its pose. */
    private void followBody(ModelAdapter adapter) {
        Object renderer = existingRenderer(adapter);
        if (renderer == null || !bipedPoses.containsKey(renderer)) {
            return;
        }
        rules = null;
        ModelBase model = adapter.createModel();
        animate(adapter, model, renderer, Collections.emptyList(), Collections.emptyList(),
                addressableParts(adapter, model), adapter.getName());
        adapter.installModel(renderer, model);
    }

    /** The renderer an armor or player model goes into: the replacement from this load, if any. */
    private Object existingRenderer(ModelAdapter adapter) {
        if (adapter.getSkinType() != null) {
            return renderManager.getSkinMap().get(adapter.getSkinType());
        }
        Object replacement = entityRenderers.get(adapter.getTargetClass());
        return replacement != null ? replacement : originalRenderers.get(adapter.getTargetClass());
    }

    private void build(ModelAdapter adapter, JemFile jem, String file, String textureHint) {
        if (!adapter.replacesRenderer()) {
            buildInPlace(adapter, jem, file, textureHint);
            return;
        }
        Map<Class<?>, Object> renderers = adapter.isEntity() ? entityRenderers : blockRenderers;
        ModelBase model = adapter.createModel();
        Object renderer = renderers.get(adapter.getTargetClass());
        boolean created = renderer == null;
        if (created) {
            renderer = adapter.createRenderer(renderManager, model);
        }

        assemble(adapter, jem, model, renderer, file, textureHint);

        if (!adapter.installModel(renderer, model)) {
            CemLog.CONTENT.warn(file, "cannot install the model into " + renderer.getClass().getSimpleName());
            return;
        }
        if (renderer instanceof Render) {
            float shadow = jem.getShadowSize() >= 0.0F ? jem.getShadowSize() : adapter.getDefaultShadowSize();
            SHADOW_SIZE.set(renderer, shadow);
        }
        if (created && renderer instanceof TileEntitySpecialRenderer) {
            ((TileEntitySpecialRenderer<?>) renderer).setRendererDispatcher(TileEntityRendererDispatcher.instance);
        }
        renderers.put(adapter.getTargetClass(), renderer);
    }

    /**
     * Puts the model into the renderer that is already in use. Other mods add layers to the player
     * renderers, and a new renderer would lose them.
     */
    private void buildInPlace(ModelAdapter adapter, JemFile jem, String file, String textureHint) {
        Object renderer = existingRenderer(adapter);
        if (renderer == null) {
            CemLog.CONTENT.warn(file, "No renderer found for " + adapter.getName());
            return;
        }
        ModelBase model = adapter.createModel();
        assemble(adapter, jem, model, renderer, file, textureHint);
        if (!adapter.installModel(renderer, model)) {
            CemLog.CONTENT.warn(file, "cannot install the model into " + renderer.getClass().getSimpleName());
            return;
        }
        if (adapter.isPlayer() && jem.getShadowSize() >= 0.0F) {
            Installers.EDITS.set(SHADOW_SIZE, renderer, jem.getShadowSize());
        }
        editedRenderers.add(renderer);
    }

    /** Builds the custom bones, attaches them to the vanilla parts and binds the animations. */
    private void assemble(ModelAdapter adapter, JemFile jem, ModelBase model, Object renderer, String file,
                          String textureHint) {
        ModelBase textureModel = BoneFactory.textureModel(jem);
        TextureOverride texture = textureOverride(jem, file, textureHint);
        Set<ModelRenderer> addressable = addressableParts(adapter, model);

        List<ModelEntry> entries = new ArrayList<>();
        List<CustomBone> bones = new ArrayList<>();
        List<ModelRenderer> parts = new ArrayList<>();
        Set<String> named = new java.util.HashSet<>();
        for (ModelEntry entry : jem.getEntries()) {
            named.add(entry.getPart());
        }
        for (ModelEntry entry : jem.getEntries()) {
            ModelRenderer part = adapter.getPart(model, entry.getPart());
            if (part == null) {
                CemLog.CONTENT.warn(file, "Model part not found: " + entry.getPart());
                continue;
            }
            CustomBone bone = BoneFactory.build(entry.getBone(), textureModel);
            bone.setTexture(texture);
            if (!entry.isAttach()) {
                clearVanillaGeometry(model, part, addressable);
                for (String linkedName : adapter.getLinkedParts(entry.getPart())) {
                    ModelRenderer linked = named.contains(linkedName) ? null : adapter.getPart(model, linkedName);
                    if (linked != null) {
                        clearVanillaGeometry(model, linked, addressable);
                    }
                }
            }
            part.addChild(bone);
            entries.add(entry);
            bones.add(bone);
            parts.add(part);
        }

        List<ModelRendererNode> topNodes = new ArrayList<>(bones.size());
        for (CustomBone bone : bones) {
            topNodes.add(new ModelRendererNode(bone));
        }
        BoneResolver resolver = new BoneResolver(name -> {
            ModelRenderer part = adapter.getPart(model, name);
            return part == null ? null : new ModelRendererNode(part);
        }, topNodes);
        AnimationCompiler compiler = new AnimationCompiler(resolver, EntityData.INSTANCE, WorldTime.INSTANCE,
                adapter.isEntity(), CemLog.CONTENT, file);
        List<AnimationProgram> programs = new ArrayList<>();
        for (int i = 0; i < bones.size(); i++) {
            AnimationProgram program = compiler.compile(entries.get(i).getAssignments(),
                    topNodes.get(i), new ModelRendererNode(parts.get(i)));
            if (program != null && program.size() > 0) {
                programs.add(program);
            }
        }
        animate(adapter, model, renderer, programs, bones, addressable, file);
    }

    private void animate(ModelAdapter adapter, ModelBase model, Object renderer, List<AnimationProgram> programs,
                         List<CustomBone> bones, Set<ModelRenderer> addressable, String file) {
        ModelRenderer root = adapter.getPart(model, PartTable.ROOT);
        boolean rootHasBones = root != null && root.childModels != null && !root.childModels.isEmpty();
        if (!adapter.isEntity() && programs.isEmpty() && !rootHasBones) {
            return;
        }
        // every vanilla part gets the animator: whichever the model draws first runs it
        List<ModelRenderer> posed = new ArrayList<>(addressable);
        for (CustomBone bone : bones) {
            collectTree(bone, posed);
        }
        java.util.function.BiConsumer<ModelBase, net.minecraft.entity.Entity> adapterHook = adapter.getPoseHook();
        java.util.function.Consumer<net.minecraft.entity.Entity> hook =
                adapterHook == null ? null : entity -> adapterHook.accept(model, entity);
        BipedPose body = adapter.isArmor() ? bipedPoses.get(renderer) : null;
        if (body != null) {
            hook = body.follower((ModelBiped) model);
        }
        ModelAnimator animator = new ModelAnimator(renderer, programs, posed, root, file, hook, rules);
        if (adapter.isArmor()) {
            animator.setArmor();
        } else if (adapter.isMainModel() && model instanceof ModelBiped && !programs.isEmpty()) {
            BipedPose pose = new BipedPose((ModelBiped) model);
            bipedPoses.put(renderer, pose);
            animator.record(pose);
        }
        for (ModelRenderer part : addressable) {
            AnimatedPart.of(part).mcpatcher$setAnimator(animator);
        }
    }

    /** Adds {@code part} and all of its descendants. */
    private static void collectTree(ModelRenderer part, List<ModelRenderer> out) {
        out.add(part);
        if (part.childModels != null) {
            for (ModelRenderer child : part.childModels) {
                collectTree(child, out);
            }
        }
    }

    /** Removes the part's boxes and the children that are neither addressable parts nor ours. */
    private static void clearVanillaGeometry(ModelBase model, ModelRenderer part, Set<ModelRenderer> addressable) {
        int listed = model.boxList.indexOf(part);
        if (listed >= 0 && !part.cubeList.isEmpty()) {
            model.boxList.set(listed, new ArrowTarget(part));
        }
        part.cubeList.clear();
        if (part.childModels != null) {
            part.childModels.removeIf(child -> !(child instanceof CustomBone) && !addressable.contains(child));
        }
    }

    private static Set<ModelRenderer> addressableParts(ModelAdapter adapter, ModelBase model) {
        Set<ModelRenderer> parts = Collections.newSetFromMap(new IdentityHashMap<>());
        for (String name : adapter.getPartNames(model)) {
            ModelRenderer part = adapter.getPart(model, name);
            if (part != null) {
                parts.add(part);
            }
        }
        return parts;
    }

    /** @return the texture override for this file, or {@code null} if none applies */
    private TextureOverride textureOverride(JemFile jem, String file, String textureHint) {
        ResourceId texture = jem.getTexture();
        if (texture == null) {
            ResourceId hint = textureHint == null ? null
                    : new ResourceId(ResourceId.DEFAULT_NAMESPACE, textureHint);
            return hint != null && resources.exists(hint)
                    ? new TextureOverride(MinecraftResourceReader.toLocation(hint)) : null;
        }
        if (!resources.exists(texture)) {
            CemLog.CONTENT.warn(file, "Texture not found: " + texture);
            return null;
        }
        return new TextureOverride(MinecraftResourceReader.toLocation(texture));
    }
}
