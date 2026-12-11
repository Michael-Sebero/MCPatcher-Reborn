package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.util.FieldRef;
import com.michaelsebero.mcpatcher.util.Reflect;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderSheep;
import net.minecraft.client.renderer.entity.layers.LayerSheepWool;

import java.util.List;

/** The ways a customised model is put into a renderer (spec 8.2, sheep wool in 9). */
final class Installers {

    private static final FieldRef MAIN_MODEL = new FieldRef(RenderLivingBase.class, "mainModel", "field_77045_g");
    private static final FieldRef LAYER_RENDERERS =
            new FieldRef(RenderLivingBase.class, "layerRenderers", "field_177097_h");
    private static final FieldRef SHEEP_WOOL_MODEL =
            new FieldRef(LayerSheepWool.class, "sheepModel", "field_177164_c");

    /** {@code RenderLivingBase.mainModel}. */
    static final ModelAdapter.ModelInstaller MAIN = (renderer, model) ->
            renderer instanceof RenderLivingBase && MAIN_MODEL.set(renderer, model);

    /** Replaces every {@code LayerSheepWool} with a new one that draws the custom wool model. */
    static final ModelAdapter.ModelInstaller SHEEP_WOOL = Installers::installSheepWool;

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
            Object layers = LAYER_RENDERERS.get(renderer);
            if (!(layers instanceof List)) {
                return false;
            }
            boolean installed = false;
            for (Object layer : (List<?>) layers) {
                if (layerClass.isInstance(layer) && field.set(layer, model)) {
                    installed = true;
                }
            }
            return installed;
        };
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
