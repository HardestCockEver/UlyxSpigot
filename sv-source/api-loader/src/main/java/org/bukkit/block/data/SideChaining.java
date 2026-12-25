package org.bukkit.block.data;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface SideChaining extends BlockData {
    SideChaining.ChainPart getSideChain();

    void setSideChain(SideChaining.ChainPart var1);

    public static enum ChainPart {
        UNCONNECTED,
        RIGHT,
        CENTER,
        LEFT;
    }
}
