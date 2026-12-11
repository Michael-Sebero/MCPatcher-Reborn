package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.block.QuadPipeline;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Connected textures, natural textures, better grass and emissive block overlays: the model is
 * swapped for one that edits its quads for this position.
 */
@Mixin(BlockModelRenderer.class)
public abstract class MixinBlockModelRenderer {

    @Shadow
    public abstract boolean renderModel(IBlockAccess world, IBakedModel model, IBlockState state, BlockPos pos,
                                        BufferBuilder buffer, boolean checkSides, long rand);

    @Inject(method = "renderModel(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/renderer/BufferBuilder;ZJ)Z",
            at = @At("HEAD"), cancellable = true)
    private void mcpatcher$wrap(IBlockAccess world, IBakedModel model, IBlockState state, BlockPos pos,
                                BufferBuilder buffer, boolean checkSides, long rand, CallbackInfoReturnable<Boolean> cir) {
        IBakedModel wrapped = QuadPipeline.wrap(world, model, state, pos);
        if (wrapped != model) {
            cir.setReturnValue(renderModel(world, wrapped, state, pos, buffer, checkSides, rand));
        }
    }
}
