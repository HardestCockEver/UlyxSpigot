package org.bukkit.inventory;

import org.bukkit.block.Jukebox;
import org.jetbrains.annotations.Nullable;

public interface JukeboxInventory extends Inventory {
    void setRecord(@Nullable ItemStack var1);

    @Nullable
    ItemStack getRecord();

    @Nullable
    Jukebox getHolder();
}
