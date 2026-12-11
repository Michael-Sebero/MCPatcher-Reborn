package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.colors.CustomColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeColorHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Grass, foliage and water colormaps. */
@Mixin(BiomeColorHelper.class)
public abstract class MixinBiomeColorHelper {

    @Inject(method = "getGrassColorAtPos", at = @At("HEAD"), cancellable = true)
    private static void mcpatcher$grass(IBlockAccess world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        int color = CustomColors.grassColor(world, pos);
        if (color != CustomColors.NONE) {
            cir.setReturnValue(color);
        }
    }

    @Inject(method = "getFoliageColorAtPos", at = @At("HEAD"), cancellable = true)
    private static void mcpatcher$foliage(IBlockAccess world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        int color = CustomColors.foliageColor(world, pos);
        if (color != CustomColors.NONE) {
            cir.setReturnValue(color);
        }
    }

    @Inject(method = "getWaterColorAtPos", at = @At("HEAD"), cancellable = true)
    private static void mcpatcher$water(IBlockAccess world, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        int color = CustomColors.waterColor(world, pos);
        if (color != CustomColors.NONE) {
            cir.setReturnValue(color);
        }
    }
}
