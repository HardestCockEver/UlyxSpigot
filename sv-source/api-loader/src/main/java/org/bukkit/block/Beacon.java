package org.bukkit.block;

import io.papermc.paper.block.LockableTileState;
import java.util.Collection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Beacon extends LockableTileState {
    @NotNull
    Collection<LivingEntity> getEntitiesInRange();

    int getTier();

    @Nullable
    PotionEffect getPrimaryEffect();

    void setPrimaryEffect(@Nullable PotionEffectType var1);

    @Nullable
    PotionEffect getSecondaryEffect();

    void setSecondaryEffect(@Nullable PotionEffectType var1);

    double getEffectRange();

    void setEffectRange(double var1);

    void resetEffectRange();
}
