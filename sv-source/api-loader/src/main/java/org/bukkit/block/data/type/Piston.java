package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Piston extends Directional {
    boolean isExtended();

    void setExtended(boolean var1);
}
