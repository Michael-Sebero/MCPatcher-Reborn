package com.michaelsebero.mcpatcher.render;

import com.michaelsebero.mcpatcher.cit.CustomItems;
import com.michaelsebero.mcpatcher.gui.CustomGuis;
import com.michaelsebero.mcpatcher.random.RandomEntities;
import com.michaelsebero.mcpatcher.random.Subject;
import com.michaelsebero.mcpatcher.sky.CustomSky;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;

/**
 * Called for every {@code TextureManager.bindTexture}: lets custom GUIs, custom elytra, random
 * entity textures and custom sun/moon textures substitute the texture that is about to be bound.
 */
public final class TextureRedirects {

    private static final ResourceLocation ELYTRA = new ResourceLocation("textures/entity/elytra.png");

    private TextureRedirects() {
    }

    public static ResourceLocation onBind(ResourceLocation location) {
        if (location == null) {
            return null;
        }
        ResourceLocation result = location;
        if (CustomGuis.isActive()) {
            result = CustomGuis.redirect(result);
        }
        Subject subject = RenderState.subject();
        if (subject != null) {
            if (ELYTRA.equals(result)) {
                EntityLivingBase living = subject.living();
                if (living != null) {
                    result = CustomItems.elytraTexture(living.getItemStackFromSlot(EntityEquipmentSlot.CHEST), result);
                }
            }
            result = RandomEntities.redirect(result, subject);
            RenderState.onBound(result);
        }
        if (CustomSky.hasTextureOverrides()) {
            result = CustomSky.redirect(result);
        }
        return result;
    }
}
