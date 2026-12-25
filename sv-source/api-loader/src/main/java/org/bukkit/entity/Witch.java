package org.bukkit.entity;

import com.destroystokyo.paper.entity.RangedEntity;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Witch extends Raider, RangedEntity {
    boolean isDrinkingPotion();

    int getPotionUseTimeLeft();

    void setPotionUseTimeLeft(int var1);

    @NotNull
    ItemStack getDrinkingPotion();

    void setDrinkingPotion(@Nullable ItemStack var1);
}
