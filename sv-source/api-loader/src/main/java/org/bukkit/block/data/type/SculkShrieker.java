package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface SculkShrieker extends Waterlogged {
    boolean isCanSummon();

    void setCanSummon(boolean var1);

    boolean isShrieking();

    void setShrieking(boolean var1);
}
