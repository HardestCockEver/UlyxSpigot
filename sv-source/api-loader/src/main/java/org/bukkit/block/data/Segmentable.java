package org.bukkit.block.data;

public interface Segmentable extends BlockData {
    int getSegmentAmount();

    void setSegmentAmount(int var1);

    int getMinimumSegmentAmount();

    int getMaximumSegmentAmount();
}
