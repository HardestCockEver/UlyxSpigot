package org.bukkit.entity;

import io.papermc.paper.potion.SuspiciousEffectEntry;
import java.util.List;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

public interface MushroomCow extends AbstractCow, io.papermc.paper.entity.Shearable {
    boolean hasEffectsForNextStew();

    @NotNull
    List<PotionEffect> getEffectsForNextStew();

    @Deprecated(forRemoval = true, since = "1.20.2")
    boolean addEffectToNextStew(@NotNull PotionEffect var1, boolean var2);

    boolean addEffectToNextStew(@NotNull SuspiciousEffectEntry var1, boolean var2);

    boolean removeEffectFromNextStew(@NotNull PotionEffectType var1);

    boolean hasEffectForNextStew(@NotNull PotionEffectType var1);

    void clearEffectsForNextStew();

    @NotNull
    MushroomCow.Variant getVariant();

    void setVariant(@NotNull MushroomCow.Variant var1);

    @Deprecated(forRemoval = true, since = "1.20.2")
    @Contract("-> fail")
    default int getStewEffectDuration() {
        throw new UnsupportedOperationException("Mushroom cows can now hold multiple effects. Use #getStewEffects");
    }

    @Deprecated(forRemoval = true, since = "1.20.2")
    @Contract("_ -> fail")
    default void setStewEffectDuration(int duration) {
        throw new UnsupportedOperationException("Mushroom cows can now hold multiple effects. Use #setStewEffects");
    }

    @Deprecated(forRemoval = true, since = "1.20.2")
    @Contract("-> fail")
    default PotionEffectType getStewEffectType() {
        throw new UnsupportedOperationException("Mushroom cows can now hold multiple effects. Use #getStewEffects");
    }

    @Deprecated(forRemoval = true, since = "1.20.2")
    @Contract("_ -> fail")
    default void setStewEffect(@Nullable PotionEffectType type) {
        throw new UnsupportedOperationException("Mushroom cows can now hold multiple effects. Use #setStewEffects");
    }

    @NotNull @Unmodifiable List<SuspiciousEffectEntry> getStewEffects();

    void setStewEffects(@NotNull List<SuspiciousEffectEntry> var1);

    public static enum Variant {
        RED,
        BROWN;
    }
}
