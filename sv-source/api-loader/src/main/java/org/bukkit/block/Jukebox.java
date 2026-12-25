package org.bukkit.block;

import io.papermc.paper.block.TileStateInventoryHolder;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.JukeboxInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Jukebox extends TileStateInventoryHolder {
    @NotNull
    Material getPlaying();

    void setPlaying(@Nullable Material var1);

    boolean hasRecord();

    @NotNull
    ItemStack getRecord();

    void setRecord(@Nullable ItemStack var1);

    boolean isPlaying();

    boolean startPlaying();

    void stopPlaying();

    boolean eject();

    @NotNull
    JukeboxInventory getInventory();

    @NotNull
    JukeboxInventory getSnapshotInventory();
}
