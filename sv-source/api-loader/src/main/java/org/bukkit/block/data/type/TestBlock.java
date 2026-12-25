package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface TestBlock extends BlockData {
    @NotNull
    TestBlock.Mode getMode();

    void setMode(@NotNull TestBlock.Mode var1);

    public static enum Mode {
        START,
        LOG,
        FAIL,
        ACCEPT;
    }
}
