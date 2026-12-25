package org.bukkit.block;

import java.util.Collection;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;
import org.bukkit.metadata.Metadatable;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

public interface BlockState extends Metadatable {
    @NotNull
    Block getBlock();

    @Deprecated(forRemoval = true, since = "1.13")
    @NotNull
    MaterialData getData();

    @NotNull
    BlockData getBlockData();

    @NotNull
    BlockState copy();

    @NotNull
    BlockState copy(@NotNull Location var1);

    @NotNull
    Material getType();

    byte getLightLevel();

    @NotNull
    World getWorld();

    int getX();

    int getY();

    int getZ();

    @NotNull
    Location getLocation();

    @Contract("null -> null; !null -> !null")
    @Nullable
    Location getLocation(@Nullable Location var1);

    @NotNull
    Chunk getChunk();

    @Deprecated(forRemoval = true, since = "1.13")
    void setData(@NotNull MaterialData var1);

    void setBlockData(@NotNull BlockData var1);

    void setType(@NotNull Material var1);

    boolean update();

    boolean update(boolean var1);

    boolean update(boolean var1, boolean var2);

    @Deprecated(since = "1.6.2", forRemoval = true)
    byte getRawData();

    @Deprecated(since = "1.6.2", forRemoval = true)
    void setRawData(byte var1);

    boolean isPlaced();

    boolean isCollidable();

    @NotNull
    default @Unmodifiable Collection<ItemStack> getDrops() {
        return this.getDrops(null);
    }

    @NotNull
    default @Unmodifiable Collection<ItemStack> getDrops(@Nullable ItemStack tool) {
        return this.getDrops(tool, null);
    }

    @NotNull
    @Unmodifiable Collection<ItemStack> getDrops(@Nullable ItemStack var1, @Nullable Entity var2);

    boolean isSuffocating();
}
