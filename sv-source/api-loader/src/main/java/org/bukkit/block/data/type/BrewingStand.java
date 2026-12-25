package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface BrewingStand extends BlockData {
    boolean hasBottle(int var1);

    void setBottle(int var1, boolean var2);

    @NotNull
    Set<Integer> getBottles();

    int getMaximumBottles();
}
