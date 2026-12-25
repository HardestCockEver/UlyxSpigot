package org.bukkit.entity;

import org.bukkit.block.data.BlockData;
import org.bukkit.material.MaterialData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Enderman extends Monster {
    boolean teleportRandomly();

    @Deprecated(forRemoval = true, since = "1.13")
    @NotNull
    MaterialData getCarriedMaterial();

    @Deprecated(forRemoval = true, since = "1.13")
    void setCarriedMaterial(@NotNull MaterialData var1);

    @Nullable
    BlockData getCarriedBlock();

    void setCarriedBlock(@Nullable BlockData var1);

    boolean teleport();

    boolean teleportTowards(@NotNull Entity var1);

    boolean isScreaming();

    void setScreaming(boolean var1);

    boolean hasBeenStaredAt();

    void setHasBeenStaredAt(boolean var1);
}
