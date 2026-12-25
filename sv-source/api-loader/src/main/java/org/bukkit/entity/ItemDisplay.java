package org.bukkit.entity;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ItemDisplay extends Display {
    @NotNull
    ItemStack getItemStack();

    void setItemStack(@Nullable ItemStack var1);

    @NotNull
    ItemDisplay.ItemDisplayTransform getItemDisplayTransform();

    void setItemDisplayTransform(@NotNull ItemDisplay.ItemDisplayTransform var1);

    public static enum ItemDisplayTransform {
        NONE,
        THIRDPERSON_LEFTHAND,
        THIRDPERSON_RIGHTHAND,
        FIRSTPERSON_LEFTHAND,
        FIRSTPERSON_RIGHTHAND,
        HEAD,
        GUI,
        GROUND,
        FIXED;
    }
}
