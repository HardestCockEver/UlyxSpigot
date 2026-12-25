package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface TNTPrimed extends Explosive {
    void setFuseTicks(int var1);

    int getFuseTicks();

    @Nullable
    Entity getSource();

    void setSource(@Nullable Entity var1);

    @Deprecated
    default Location getSourceLoc() {
        return this.getOrigin();
    }

    void setBlockData(@NotNull BlockData var1);

    @NotNull
    BlockData getBlockData();
}
