package org.bukkit.damage;

import com.google.common.base.Preconditions;
import io.papermc.paper.InternalAPIBridge;
import org.bukkit.Sound;
import org.jetbrains.annotations.NotNull;

public interface DamageEffect {
    DamageEffect HURT = getDamageEffect("hurt");
    DamageEffect THORNS = getDamageEffect("thorns");
    DamageEffect DROWNING = getDamageEffect("drowning");
    DamageEffect BURNING = getDamageEffect("burning");
    DamageEffect POKING = getDamageEffect("poking");
    DamageEffect FREEZING = getDamageEffect("freezing");

    @NotNull
    private static DamageEffect getDamageEffect(@NotNull String key) {
        return (DamageEffect)Preconditions.checkNotNull(InternalAPIBridge.get().getDamageEffect(key), "No DamageEffect found for %s. This is a bug.", key);
    }

    @NotNull
    Sound getSound();
}
