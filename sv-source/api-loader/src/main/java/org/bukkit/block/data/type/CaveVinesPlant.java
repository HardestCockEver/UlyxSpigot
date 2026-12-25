package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface CaveVinesPlant extends BlockData {
    @Deprecated
    default boolean isBerries() {
        return this.hasBerries();
    }

    boolean hasBerries();

    void setBerries(boolean var1);
}
