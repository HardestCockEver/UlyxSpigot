package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface CommandBlock extends Directional {
    boolean isConditional();

    void setConditional(boolean var1);
}
