package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.data.Directional;
import org.jetbrains.annotations.NotNull;

public interface ChiseledBookshelf extends Directional {
    boolean isSlotOccupied(int var1);

    void setSlotOccupied(int var1, boolean var2);

    @NotNull
    Set<Integer> getOccupiedSlots();

    int getMaximumOccupiedSlots();
}
