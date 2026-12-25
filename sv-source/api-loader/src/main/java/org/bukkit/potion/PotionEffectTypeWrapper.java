package org.bukkit.potion;

import org.jetbrains.annotations.NotNull;

@Deprecated(since = "1.20.3", forRemoval = true)
public abstract class PotionEffectTypeWrapper extends PotionEffectType {
    protected PotionEffectTypeWrapper() {
    }

    @NotNull
    public PotionEffectType getType() {
        return this;
    }
}
