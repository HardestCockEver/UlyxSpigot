package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface EnderSignal extends Entity {
    @Nullable
    Location getTargetLocation();

    void setTargetLocation(@NotNull Location var1);

    void setTargetLocation(@NotNull Location var1, boolean var2);

    boolean getDropItem();

    void setDropItem(boolean var1);

    @NotNull
    ItemStack getItem();

    void setItem(@Nullable ItemStack var1);

    int getDespawnTimer();

    void setDespawnTimer(int var1);
}
