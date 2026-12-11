package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.block.BlockLayers;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom block render layers ({@code optifine/block.properties}) and overlay passes. */
@Mixin(Block.class)
public abstract class MixinBlock {

    @Inject(method = "canRenderInLayer", at = @At("HEAD"), cancellable = true, remap = false)
    private void mcpatcher$layer(IBlockState state, BlockRenderLayer layer, CallbackInfoReturnable<Boolean> cir) {
        Boolean result = BlockLayers.canRenderInLayer(state, layer);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
