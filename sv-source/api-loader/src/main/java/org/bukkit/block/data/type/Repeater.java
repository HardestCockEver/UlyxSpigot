package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;

public interface Repeater extends Directional, Powerable {
    int getDelay();

    void setDelay(int var1);

    int getMinimumDelay();

    int getMaximumDelay();

    boolean isLocked();

    void setLocked(boolean var1);
}
