package org.bukkit.block.data.type;

import org.bukkit.block.data.Hatchable;

public interface TurtleEgg extends Hatchable {
    int getEggs();

    void setEggs(int var1);

    int getMinimumEggs();

    int getMaximumEggs();
}
