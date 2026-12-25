package org.bukkit;

import org.jetbrains.annotations.NotNull;

public interface SoundGroup {
    float getVolume();

    float getPitch();

    @NotNull
    Sound getBreakSound();

    @NotNull
    Sound getStepSound();

    @NotNull
    Sound getPlaceSound();

    @NotNull
    Sound getHitSound();

    @NotNull
    Sound getFallSound();
}
