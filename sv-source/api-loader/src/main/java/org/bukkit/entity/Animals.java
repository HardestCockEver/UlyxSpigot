package org.bukkit.entity;

import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Animals extends Breedable {
    @Nullable
    UUID getBreedCause();

    void setBreedCause(@Nullable UUID var1);

    boolean isLoveMode();

    int getLoveModeTicks();

    void setLoveModeTicks(int var1);

    boolean isBreedItem(@NotNull ItemStack var1);

    boolean isBreedItem(@NotNull Material var1);
}
