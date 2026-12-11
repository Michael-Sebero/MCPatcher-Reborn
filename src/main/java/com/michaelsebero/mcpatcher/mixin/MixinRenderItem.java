package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.cit.CustomItems;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom item textures and enchantment glints. */
@Mixin(RenderItem.class)
public abstract class MixinRenderItem {

    @Unique
    private ItemStack mcpatcher$stack = ItemStack.EMPTY;

    @Inject(method = "getItemModelWithOverrides", at = @At("RETURN"), cancellable = true)
    private void mcpatcher$customModel(ItemStack stack, World world, EntityLivingBase entity,
                                       CallbackInfoReturnable<IBakedModel> cir) {
        IBakedModel original = cir.getReturnValue();
        IBakedModel custom = CustomItems.getModel(stack, original);
        if (custom != original) {
            cir.setReturnValue(custom);
        }
    }

    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V",
            at = @At("HEAD"))
    private void mcpatcher$captureStack(ItemStack stack, IBakedModel model, CallbackInfo ci) {
        mcpatcher$stack = stack;
    }

    @Inject(method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/IBakedModel;)V",
            at = @At("RETURN"))
    private void mcpatcher$releaseStack(ItemStack stack, IBakedModel model, CallbackInfo ci) {
        mcpatcher$stack = ItemStack.EMPTY;
    }

    @ModifyArg(method = "renderEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V"))
    private ResourceLocation mcpatcher$glint(ResourceLocation original) {
        return CustomItems.glintTexture(mcpatcher$stack, original);
    }
}
