package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.colors.CustomColors;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overworld fog colormap ({@code fog0.png}). */
@Mixin(WorldProvider.class)
public abstract class MixinWorldProvider {

    @Shadow
    protected World world;

    @Inject(method = "getFogColor", at = @At("HEAD"), cancellable = true)
    private void mcpatcher$fog(float celestialAngle, float partialTicks, CallbackInfoReturnable<Vec3d> cir) {
        if (world != null && world.isRemote) {
            Vec3d color = CustomColors.fogColor(world, celestialAngle);
            if (color != null) {
                cir.setReturnValue(color);
            }
        }
    }
}
