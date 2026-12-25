package org.bukkit.block.data;

public interface Brushable extends BlockData {
    int getDusted();

    void setDusted(int var1);

    int getMaximumDusted();
}
