package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface StructureBlock extends BlockData {
    @NotNull
    StructureBlock.Mode getMode();

    void setMode(@NotNull StructureBlock.Mode var1);

    public static enum Mode {
        SAVE,
        LOAD,
        CORNER,
        DATA;
    }
}
