package com.michaelsebero.mcpatcher.mixin;

import com.michaelsebero.mcpatcher.block.SpriteHooks;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Registers extra sprites after the models have requested theirs and before stitching. */
@Mixin(TextureMap.class)
public abstract class MixinTextureMap {

    @Shadow
    @Final
    private Map<String, TextureAtlasSprite> mapRegisteredSprites;

    @Inject(method = "loadTextureAtlas", at = @At("HEAD"))
    private void mcpatcher$beforeStitch(IResourceManager manager, CallbackInfo ci) {
        SpriteHooks.beforeStitch((TextureMap) (Object) this, mapRegisteredSprites);
    }
}
