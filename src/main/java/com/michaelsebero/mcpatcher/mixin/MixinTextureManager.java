package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.render.TextureRedirects;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextureManager.class)
public abstract class MixinTextureManager {

    @ModifyVariable(method = "bindTexture", at = @At("HEAD"), argsOnly = true)
    private ResourceLocation mcpatcher$redirect(ResourceLocation location) {
        return TextureRedirects.onBind(location);
    }
}
