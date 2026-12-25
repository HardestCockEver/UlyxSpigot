package org.bukkit.damage;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface DamageSource {
    @NotNull
    DamageType getDamageType();

    @Nullable
    Entity getCausingEntity();

    @Nullable
    Entity getDirectEntity();

    @Nullable
    Location getDamageLocation();

    @Nullable
    Location getSourceLocation();

    boolean isIndirect();

    float getFoodExhaustion();

    boolean scalesWithDifficulty();

    @NotNull
    static DamageSource.Builder builder(@NotNull DamageType damageType) {
        return Bukkit.getUnsafe().createDamageSourceBuilder(damageType);
    }

    public interface Builder {
        @NotNull
        DamageSource.Builder withCausingEntity(@NotNull Entity var1);

        @NotNull
        DamageSource.Builder withDirectEntity(@NotNull Entity var1);

        @NotNull
        DamageSource.Builder withDamageLocation(@NotNull Location var1);

        @NotNull
        DamageSource build();
    }
}
