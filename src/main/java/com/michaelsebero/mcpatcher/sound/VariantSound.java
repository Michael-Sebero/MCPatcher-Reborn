package com.michaelsebero.mcpatcher.sound;

import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.Sound;
import net.minecraft.client.audio.SoundEventAccessor;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

import javax.annotation.Nullable;

/**
 * Plays a variant in place of another sound: position, category and the caller's volume and pitch
 * stay those of the original, the sound file comes from the variant's accessor.
 */
final class VariantSound implements ISound {

    private final ISound original;
    private final ResourceLocation variant;
    @Nullable
    private Sound sound;

    VariantSound(ISound original, ResourceLocation variant) {
        this.original = original;
        this.variant = variant;
    }

    @Override
    public ResourceLocation getSoundLocation() {
        return original.getSoundLocation();
    }

    @Override
    @Nullable
    public SoundEventAccessor createAccessor(SoundHandler handler) {
        SoundEventAccessor vanilla = original.createAccessor(handler);
        SoundEventAccessor accessor = handler.getAccessor(variant);
        if (accessor == null) {
            sound = original.getSound();
            return vanilla;
        }
        sound = accessor.cloneEntry();
        return vanilla != null ? vanilla : accessor;
    }

    @Override
    public Sound getSound() {
        return sound != null ? sound : original.getSound();
    }

    @Override
    public SoundCategory getCategory() {
        return original.getCategory();
    }

    @Override
    public boolean canRepeat() {
        return original.canRepeat();
    }

    @Override
    public int getRepeatDelay() {
        return original.getRepeatDelay();
    }

    @Override
    public float getVolume() {
        return rescale(original.getVolume(), original.getSound().getVolume(), getSound().getVolume());
    }

    @Override
    public float getPitch() {
        return rescale(original.getPitch(), original.getSound().getPitch(), getSound().getPitch());
    }

    /** {@code value} includes the vanilla sound's own factor; swaps it for the variant's. */
    private static float rescale(float value, float vanillaFactor, float variantFactor) {
        if (vanillaFactor <= 1.0E-4F) {
            return value * variantFactor;
        }
        return value / vanillaFactor * variantFactor;
    }

    @Override
    public float getXPosF() {
        return original.getXPosF();
    }

    @Override
    public float getYPosF() {
        return original.getYPosF();
    }

    @Override
    public float getZPosF() {
        return original.getZPosF();
    }

    @Override
    public AttenuationType getAttenuationType() {
        return original.getAttenuationType();
    }
}
