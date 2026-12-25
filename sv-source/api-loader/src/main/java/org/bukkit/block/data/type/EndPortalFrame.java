package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface EndPortalFrame extends Directional {
    boolean hasEye();

    void setEye(boolean var1);
}
