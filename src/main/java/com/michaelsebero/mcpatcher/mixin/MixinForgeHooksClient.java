package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.cit.CustomItems;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom armor textures (CIT {@code type=armor}). */
@Mixin(value = ForgeHooksClient.class, remap = false)
public abstract class MixinForgeHooksClient {

    @Inject(method = "getArmorTexture", at = @At("RETURN"), cancellable = true)
    private static void mcpatcher$armor(Entity entity, ItemStack armor, String fallback, EntityEquipmentSlot slot,
                                        String type, CallbackInfoReturnable<String> cir) {
        String original = cir.getReturnValue();
        String custom = CustomItems.armorTexture(armor, original, slot);
        if (custom != null && !custom.equals(original)) {
            cir.setReturnValue(custom);
        }
    }
}
