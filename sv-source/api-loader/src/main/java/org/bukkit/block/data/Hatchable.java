package org.bukkit.block.data;

public interface Hatchable extends BlockData {
    int getHatch();

    void setHatch(int var1);

    int getMaximumHatch();
}
