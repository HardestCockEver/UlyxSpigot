package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Dispenser extends Directional {
    boolean isTriggered();

    void setTriggered(boolean var1);
}
