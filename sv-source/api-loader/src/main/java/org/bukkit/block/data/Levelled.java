package org.bukkit.block.data;

public interface Levelled extends BlockData {
    int getLevel();

    void setLevel(int var1);

    int getMaximumLevel();

    int getMinimumLevel();
}
