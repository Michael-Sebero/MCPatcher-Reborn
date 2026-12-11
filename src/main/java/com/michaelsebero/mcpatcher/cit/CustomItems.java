package com.michaelsebero.mcpatcher.cit;

import com.google.common.collect.ImmutableList;
import com.michaelsebero.mcpatcher.MCPConfig;
import com.michaelsebero.mcpatcher.block.QuadUtil;
import com.michaelsebero.mcpatcher.block.SpriteHooks;
import com.michaelsebero.mcpatcher.util.MCPLog;
import com.michaelsebero.mcpatcher.util.Resources;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.ItemLayerModel;
import net.minecraftforge.common.model.TRSRTransformation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Custom item textures ({@code optifine/cit/**.properties}, also {@code mcpatcher/cit}): item,
 * armor, elytra and enchantment-glint textures chosen by item, damage, stack size, enchantments
 * and NBT.
 */
public final class CustomItems {

    private static List<CitProperties> items = Collections.emptyList();
    private static List<CitProperties> armor = Collections.emptyList();
    private static List<CitProperties> elytra = Collections.emptyList();
    private static List<CitProperties> enchantments = Collections.emptyList();
    private static final Map<CitProperties, Map<IBakedModel, IBakedModel>> MODELS = new IdentityHashMap<>();

    private CustomItems() {
    }

    public static void load() {
        items = armor = elytra = enchantments = Collections.emptyList();
        MODELS.clear();
        if (!MCPConfig.customItems) {
            return;
        }
        List<ResourceLocation> files = new ArrayList<>(Resources.list("optifine/cit", ".properties"));
        files.addAll(Resources.list("mcpatcher/cit", ".properties"));
        List<CitProperties> all = new ArrayList<>();
        for (ResourceLocation file : files) {
            Properties properties = Resources.properties(file);
            if (properties == null) {
                continue;
            }
            CitProperties cit = CitProperties.parse(file, properties);
            if (cit != null) {
                all.add(cit);
            }
        }
        // Higher weight first, then by file name.
        all.sort((a, b) -> a.weight != b.weight ? Integer.compare(b.weight, a.weight)
                : a.file.toString().compareTo(b.file.toString()));
        List<CitProperties> i = new ArrayList<>();
        List<CitProperties> a = new ArrayList<>();
        List<CitProperties> e = new ArrayList<>();
        List<CitProperties> g = new ArrayList<>();
        for (CitProperties cit : all) {
            switch (cit.type) {
                case ITEM:
                    i.add(cit);
                    registerSprites(cit);
                    break;
                case ARMOR:
                    a.add(cit);
                    break;
                case ELYTRA:
                    e.add(cit);
                    break;
                case ENCHANTMENT:
                    g.add(cit);
                    break;
            }
        }
        items = i;
        armor = a;
        elytra = e;
        enchantments = g;
        if (!all.isEmpty()) {
            MCPLog.info("Custom items: {} item, {} armor, {} elytra, {} enchantment rules",
                    i.size(), a.size(), e.size(), g.size());
        }
    }

    private static void registerSprites(CitProperties cit) {
        if (cit.texture != null) {
            SpriteHooks.request(cit.texture);
        }
        for (ResourceLocation texture : cit.textures.values()) {
            SpriteHooks.request(texture);
        }
    }

    public static void resolve(TextureMap map) {
        MODELS.clear();
    }

    /** Clears the baked replacement models (models were rebaked). */
    public static void clearModels() {
        MODELS.clear();
    }

    @Nullable
    private static CitProperties match(List<CitProperties> list, ItemStack stack) {
        for (CitProperties cit : list) {
            if (cit.matches(stack)) {
                return cit;
            }
        }
        return null;
    }

    /** @return the model to draw for the stack: a custom one, or {@code original} */
    public static IBakedModel getModel(ItemStack stack, IBakedModel original) {
        if (items.isEmpty() || stack.isEmpty() || original == null || original.isBuiltInRenderer()) {
            return original;
        }
        CitProperties cit = match(items, stack);
        if (cit == null) {
            return original;
        }
        Map<IBakedModel, IBakedModel> cache = MODELS.computeIfAbsent(cit, c -> new IdentityHashMap<>());
        IBakedModel model = cache.get(original);
        if (model == null) {
            try {
                model = bake(cit, original);
            } catch (RuntimeException e) {
                MCPLog.warnOnce("cit-bake:" + cit.file, "Cannot build the item model of " + cit.file + ": " + e);
                model = original;
            }
            cache.put(original, model);
        }
        return model;
    }

    private static TextureAtlasSprite sprite(ResourceLocation file) {
        TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
        TextureAtlasSprite sprite = SpriteHooks.lookup(map, file);
        return sprite != null ? sprite : map.getMissingSprite();
    }

    private static String baseName(TextureAtlasSprite sprite) {
        String name = sprite.getIconName();
        return name.substring(name.lastIndexOf('/') + 1);
    }

    private static IBakedModel bake(CitProperties cit, IBakedModel original) {
        List<BakedQuad> quads = new ArrayList<>(original.getQuads(null, null, 0L));
        for (EnumFacing face : EnumFacing.values()) {
            quads.addAll(original.getQuads(null, face, 0L));
        }
        if (original.isGui3d()) {
            // A block-like item: retexture the matching faces in place.
            Map<EnumFacing, List<BakedQuad>> faces = new HashMap<>();
            List<BakedQuad> general = new ArrayList<>();
            for (BakedQuad quad : original.getQuads(null, null, 0L)) {
                general.add(retexture(cit, quad));
            }
            for (EnumFacing face : EnumFacing.values()) {
                List<BakedQuad> list = new ArrayList<>();
                for (BakedQuad quad : original.getQuads(null, face, 0L)) {
                    list.add(retexture(cit, quad));
                }
                faces.put(face, list);
            }
            return new CitModel(original, general, faces);
        }
        // A generated (flat) item: rebuild it from its layers, replacing the layer textures.
        TreeMap<Integer, TextureAtlasSprite> layers = new TreeMap<>();
        for (BakedQuad quad : quads) {
            layers.putIfAbsent(Math.max(0, quad.getTintIndex()), quad.getSprite());
        }
        if (layers.isEmpty()) {
            return original;
        }
        ImmutableList.Builder<ResourceLocation> textures = ImmutableList.builder();
        int index = 0;
        for (TextureAtlasSprite sprite : layers.values()) {
            ResourceLocation replacement = cit.textures.get(baseName(sprite));
            if (replacement == null && index == 0) {
                replacement = cit.texture;
            }
            String name = replacement != null ? sprite(replacement).getIconName() : sprite.getIconName();
            textures.add(new ResourceLocation(name));
            index++;
        }
        TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
        IBakedModel baked = new ItemLayerModel(textures.build()).bake(TRSRTransformation.identity(),
                DefaultVertexFormats.ITEM, location -> map.getAtlasSprite(location.toString()));
        List<BakedQuad> general = new ArrayList<>(baked.getQuads(null, null, 0L));
        Map<EnumFacing, List<BakedQuad>> faces = new HashMap<>();
        for (EnumFacing face : EnumFacing.values()) {
            faces.put(face, baked.getQuads(null, face, 0L));
        }
        return new CitModel(original, general, faces);
    }

    private static BakedQuad retexture(CitProperties cit, BakedQuad quad) {
        ResourceLocation replacement = cit.textureFor(baseName(quad.getSprite()));
        return replacement == null ? quad : QuadUtil.retexture(quad, sprite(replacement));
    }

    /** @return the armor texture to use, or {@code original} */
    public static String armorTexture(ItemStack stack, String original, EntityEquipmentSlot slot) {
        if (armor.isEmpty() || stack.isEmpty()) {
            return original;
        }
        CitProperties cit = match(armor, stack);
        if (cit == null) {
            return original;
        }
        ResourceLocation originalLocation = new ResourceLocation(original);
        String base = Resources.baseName(originalLocation.getPath());
        ResourceLocation replacement = cit.textures.get(base);
        if (replacement == null && cit.textures.isEmpty()) {
            replacement = cit.texture;
        }
        return replacement == null ? original : replacement.toString();
    }

    /** @return the elytra texture to use, or {@code original} */
    public static ResourceLocation elytraTexture(ItemStack stack, ResourceLocation original) {
        if (elytra.isEmpty() || stack.isEmpty()) {
            return original;
        }
        CitProperties cit = match(elytra, stack);
        if (cit == null) {
            return original;
        }
        ResourceLocation replacement = cit.textureFor(Resources.baseName(original.getPath()));
        return replacement == null ? original : replacement;
    }

    /** @return the enchantment glint texture for the stack, or {@code original} */
    public static ResourceLocation glintTexture(@Nullable ItemStack stack, ResourceLocation original) {
        if (enchantments.isEmpty() || stack == null || stack.isEmpty()) {
            return original;
        }
        CitProperties cit = match(enchantments, stack);
        return cit == null || cit.texture == null ? original : cit.texture;
    }
}
