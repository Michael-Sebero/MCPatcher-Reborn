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
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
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

    ModelLoadSession(MinecraftResourceReader resources, RenderManager renderManager) {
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
    }

    private void build(ModelAdapter adapter, JemFile jem, String file, String textureHint) {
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

    /** Builds the custom bones, attaches them to the vanilla parts and binds the animations. */
    private void assemble(ModelAdapter adapter, JemFile jem, ModelBase model, Object renderer, String file,
                          String textureHint) {
        ModelBase textureModel = BoneFactory.textureModel(jem);
        TextureOverride texture = textureOverride(adapter, jem, renderer, file, textureHint);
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
                clearVanillaGeometry(part, addressable);
                for (String linkedName : adapter.getLinkedParts(entry.getPart())) {
                    ModelRenderer linked = named.contains(linkedName) ? null : adapter.getPart(model, linkedName);
                    if (linked != null) {
                        clearVanillaGeometry(linked, addressable);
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
        ModelRenderer root = adapter.getPart(model, PartTable.ROOT);
        boolean rootHasBones = root != null && root.childModels != null && !root.childModels.isEmpty();
        if (adapter.isEntity() || !programs.isEmpty() || rootHasBones) {
            // every vanilla part gets the animator: whichever the model draws first runs it
            List<ModelRenderer> posed = new ArrayList<>(addressable);
            for (CustomBone bone : bones) {
                collectTree(bone, posed);
            }
            java.util.function.BiConsumer<ModelBase, net.minecraft.entity.Entity> hook = adapter.getPoseHook();
            ModelAnimator animator = new ModelAnimator(renderer, programs, posed, root, file,
                    hook == null ? null : entity -> hook.accept(model, entity), rules);
            for (ModelRenderer part : addressable) {
                AnimatedPart.of(part).mcpatcher$setAnimator(animator);
            }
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
    private static void clearVanillaGeometry(ModelRenderer part, Set<ModelRenderer> addressable) {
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
    private TextureOverride textureOverride(ModelAdapter adapter, JemFile jem, Object renderer, String file,
                                            String textureHint) {
        ResourceId texture = jem.getTexture();
        if (texture == null && textureHint != null && renderer instanceof RenderLivingBase
                && TextureOverride.isSupported()) {
            ResourceId hint = new ResourceId(ResourceId.DEFAULT_NAMESPACE, textureHint);
            return resources.exists(hint) ? new TextureOverride(MinecraftResourceReader.toLocation(hint)) : null;
        }
        if (texture == null) {
            return null;
        }
        if (!adapter.isEntity() || !(renderer instanceof RenderLivingBase)) {
            CemLog.CONTENT.warn(file, "'texture' is only supported for living entities and is ignored");
            return null;
        }
        if (!resources.exists(texture)) {
            CemLog.CONTENT.warn(file, "Texture not found: " + texture);
            return null;
        }
        if (!TextureOverride.isSupported()) {
            return null;
        }
        return new TextureOverride(MinecraftResourceReader.toLocation(texture));
    }
}
