package com.michaelsebero.mcpatcher.sound;

import net.minecraft.client.audio.Sound;
import net.minecraft.util.ResourceLocation;

/** A sound file outside {@code sounds/}, e.g. {@code esf/entity/chicken/quack.ogg}. */
final class PathSound extends Sound {

    private final ResourceLocation file;

    PathSound(ResourceLocation file, float volume, float pitch, int weight, boolean streaming) {
        super(file.toString(), volume, pitch, weight, Type.FILE, streaming);
        this.file = file;
    }

    @Override
    public ResourceLocation getSoundAsOggLocation() {
        return file;
    }
}
