package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderSheep;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerSheepWool;

import java.util.Collections;
import java.util.List;

/** The ways a customised model is put into a renderer (spec 8.2, sheep wool in 9). */
final class Installers {

    /** Every change made to a renderer that existed before, undone on reload. */
    static final RendererEdits EDITS = new RendererEdits();

    private static final FieldRef MAIN_MODEL = new FieldRef(RenderLivingBase.class, "mainModel", "field_77045_g");
    private static final FieldRef LAYER_RENDERERS =
            new FieldRef(RenderLivingBase.class, "layerRenderers", "field_177097_h");
    private static final FieldRef SHEEP_WOOL_MODEL =
            new FieldRef(LayerSheepWool.class, "sheepModel", "field_177164_c");
    private static final FieldRef CUSTOM_HEAD_PART =
            new FieldRef(LayerCustomHead.class, "modelRenderer", "field_177209_a");
    private static final FieldRef ARMOR_LEGGINGS =
            new FieldRef(LayerBipedArmor.class, "modelLeggings", "field_177189_c");
    private static final FieldRef ARMOR_OUTER =
            new FieldRef(LayerBipedArmor.class, "modelArmor", "field_177186_d");

    /** {@code RenderLivingBase.mainModel}. */
    static final ModelAdapter.ModelInstaller MAIN = Installers::installMain;

    /** Replaces every {@code LayerSheepWool} with a new one that draws the custom wool model. */
    static final ModelAdapter.ModelInstaller SHEEP_WOOL = Installers::installSheepWool;

    /** The thinner armor model, worn as leggings. */
    static final ModelAdapter.ModelInstaller INNER_ARMOR = (renderer, model) ->
            installArmor(renderer, model, ARMOR_LEGGINGS);

    /** The armor model of the helmet, chestplate and boots. */
    static final ModelAdapter.ModelInstaller OUTER_ARMOR = (renderer, model) ->
            installArmor(renderer, model, ARMOR_OUTER);

    private Installers() {
    }

    /** A model field of the renderer, declared on {@code owner} or one of its superclasses. */
    static ModelAdapter.ModelInstaller field(Class<?> owner, String mcpName, String srgName) {
        FieldRef field = new FieldRef(owner, mcpName, srgName);
        return (renderer, model) -> owner.isInstance(renderer) && field.set(renderer, model);
    }

    /** Sets the model field of every layer of {@code layerClass} in the renderer. */
    static ModelAdapter.ModelInstaller layer(Class<?> layerClass, String mcpName, String srgName) {
        FieldRef field = new FieldRef(layerClass, mcpName, srgName);
        return (renderer, model) -> {
            boolean installed = false;
            for (Object layer : layers(renderer)) {
                if (layerClass.isInstance(layer) && field.set(layer, model)) {
                    installed = true;
                }
            }
            return installed;
        };
    }

    private static List<?> layers(Object renderer) {
        Object layers = LAYER_RENDERERS.get(renderer);
        return layers instanceof List ? (List<?>) layers : Collections.emptyList();
    }

    /** Worn heads and blocks are positioned by a head part the layer keeps, so it gets the new one. */
    private static boolean installMain(Object renderer, ModelBase model) {
        if (!(renderer instanceof RenderLivingBase) || !EDITS.set(MAIN_MODEL, renderer, model)) {
            return false;
        }
        ModelRenderer head = model instanceof ModelBiped ? ((ModelBiped) model).bipedHead
                : model instanceof ModelVillager ? ((ModelVillager) model).villagerHead : null;
        if (head != null) {
            for (Object layer : layers(renderer)) {
                if (layer instanceof LayerCustomHead) {
                    EDITS.set(CUSTOM_HEAD_PART, layer, head);
                }
            }
        }
        return true;
    }

    /** Only the vanilla model is replaced: armor layers of other mods may use their own. */
    private static boolean installArmor(Object renderer, ModelBase model, FieldRef field) {
        boolean installed = false;
        for (Object layer : layers(renderer)) {
            if (layer instanceof LayerBipedArmor) {
                Object current = field.get(layer);
                if (current != null && current.getClass() == model.getClass() && EDITS.set(field, layer, model)) {
                    installed = true;
                }
            }
        }
        return installed;
    }

    private static boolean installSheepWool(Object renderer, ModelBase model) {
        if (!(renderer instanceof RenderSheep) || !SHEEP_WOOL_MODEL.isAvailable()) {
            return false;
        }
        Object layers = LAYER_RENDERERS.get(renderer);
        if (!(layers instanceof List)) {
            return false;
        }
        @SuppressWarnings("unchecked")
        List<Object> layerList = (List<Object>) layers;
        LayerSheepWool layer = new LayerSheepWool((RenderSheep) renderer);
        if (!SHEEP_WOOL_MODEL.set(layer, model)) {
            return false;
        }
        layerList.removeIf(existing -> existing instanceof LayerSheepWool);
        layerList.add(layer);
        return true;
    }
}
