package org.bukkit.block.data.type;

import org.bukkit.block.data.AnaloguePowerable;

public interface DaylightDetector extends AnaloguePowerable {
    boolean isInverted();

    void setInverted(boolean var1);
}
