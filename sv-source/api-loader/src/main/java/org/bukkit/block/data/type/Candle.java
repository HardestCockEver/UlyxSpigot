package org.bukkit.block.data.type;

import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Waterlogged;

public interface Candle extends Lightable, Waterlogged {
    int getCandles();

    void setCandles(int var1);

    int getMaximumCandles();

    int getMinimumCandles();
}
