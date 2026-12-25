package org.bukkit.entity;

import com.destroystokyo.paper.entity.RangedEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Wither extends Monster, Boss, RangedEntity {
    @Override
    void setTarget(@Nullable LivingEntity var1);

    void setTarget(@NotNull Wither.Head var1, @Nullable LivingEntity var2);

    @Nullable
    LivingEntity getTarget(@NotNull Wither.Head var1);

    @Deprecated(forRemoval = true)
    int getInvulnerabilityTicks();

    @Deprecated(forRemoval = true)
    void setInvulnerabilityTicks(int var1);

    boolean isCharged();

    int getInvulnerableTicks();

    void setInvulnerableTicks(int var1);

    boolean canTravelThroughPortals();

    void setCanTravelThroughPortals(boolean var1);

    void enterInvulnerabilityPhase();

    public static enum Head {
        CENTER,
        LEFT,
        RIGHT;
    }
}
