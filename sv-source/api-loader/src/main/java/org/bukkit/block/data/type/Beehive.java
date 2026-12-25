package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Beehive extends Directional {
    int getHoneyLevel();

    void setHoneyLevel(int var1);

    int getMaximumHoneyLevel();
}
