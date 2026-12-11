package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.colors.CustomColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Sky colormap ({@code sky0.png}). */
@Mixin(World.class)
public abstract class MixinWorld {

    @Redirect(method = "getSkyColorBody", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/client/ForgeHooksClient;getSkyBlendColour(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)I"))
    private int mcpatcher$skyColor(World world, BlockPos pos) {
        int color = CustomColors.skyColor(world, pos);
        return color != CustomColors.NONE ? color : ForgeHooksClient.getSkyBlendColour(world, pos);
    }
}
