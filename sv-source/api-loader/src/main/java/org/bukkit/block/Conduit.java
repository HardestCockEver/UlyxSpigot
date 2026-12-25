package org.bukkit.block;

import java.util.Collection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Conduit extends TileState {
    boolean isActive();

    boolean isHunting();

    @NotNull
    Collection<Block> getFrameBlocks();

    int getFrameBlockCount();

    int getRange();

    boolean setTarget(@Nullable LivingEntity var1);

    @Nullable
    LivingEntity getTarget();

    boolean hasTarget();

    @NotNull
    BoundingBox getHuntingArea();
}
