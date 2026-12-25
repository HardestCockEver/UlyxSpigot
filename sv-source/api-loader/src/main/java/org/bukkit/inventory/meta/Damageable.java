package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Damageable extends ItemMeta {
    boolean hasDamage();

    int getDamage();

    void setDamage(int var1);

    boolean hasDamageValue();

    void resetDamage();

    boolean hasMaxDamage();

    int getMaxDamage();

    void setMaxDamage(@Nullable Integer var1);

    @NotNull
    Damageable clone();
}
