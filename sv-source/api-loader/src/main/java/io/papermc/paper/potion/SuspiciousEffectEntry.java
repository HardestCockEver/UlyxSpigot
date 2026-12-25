package io.papermc.paper.potion;

import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;

@NullMarked
public sealed interface SuspiciousEffectEntry permits SuspiciousEffectEntryImpl {
    PotionEffectType effect();

    int duration();

    @Contract(value = "_, _ -> new", pure = true)
    static SuspiciousEffectEntry create(PotionEffectType effectType, int duration) {
        return new SuspiciousEffectEntryImpl(effectType, duration);
    }
}
