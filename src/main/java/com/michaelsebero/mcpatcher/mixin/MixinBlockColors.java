package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.colors.CustomColors;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

/** Block colormaps: custom, pine, birch, redstone, stems and lily pads. */
@Mixin(BlockColors.class)
public abstract class MixinBlockColors {

    @Inject(method = "colorMultiplier", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$color(IBlockState state, @Nullable IBlockAccess world, @Nullable BlockPos pos, int tintIndex,
                                 CallbackInfoReturnable<Integer> cir) {
        int color = CustomColors.blockColor(state, world, pos, tintIndex);
        if (color != CustomColors.NONE) {
            cir.setReturnValue(color);
        }
    }
}
