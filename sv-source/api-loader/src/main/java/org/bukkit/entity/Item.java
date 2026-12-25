package org.bukkit.entity;

import io.papermc.paper.entity.Frictional;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Item extends Entity, Frictional {
    @NotNull
    ItemStack getItemStack();

    void setItemStack(@NotNull ItemStack var1);

    int getPickupDelay();

    void setPickupDelay(int var1);

    void setUnlimitedLifetime(boolean var1);

    boolean isUnlimitedLifetime();

    void setOwner(@Nullable UUID var1);

    @Nullable
    UUID getOwner();

    void setThrower(@Nullable UUID var1);

    @Nullable
    UUID getThrower();

    boolean canMobPickup();

    void setCanMobPickup(boolean var1);

    boolean canPlayerPickup();

    void setCanPlayerPickup(boolean var1);

    boolean willAge();

    void setWillAge(boolean var1);

    int getHealth();

    void setHealth(int var1);
}
