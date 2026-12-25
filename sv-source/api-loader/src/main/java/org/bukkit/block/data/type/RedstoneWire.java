package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.AnaloguePowerable;
import org.jetbrains.annotations.NotNull;

public interface RedstoneWire extends AnaloguePowerable {
    @NotNull
    RedstoneWire.Connection getFace(@NotNull BlockFace var1);

    void setFace(@NotNull BlockFace var1, @NotNull RedstoneWire.Connection var2);

    @NotNull
    Set<BlockFace> getAllowedFaces();

    public static enum Connection {
        UP,
        SIDE,
        NONE;
    }
}
