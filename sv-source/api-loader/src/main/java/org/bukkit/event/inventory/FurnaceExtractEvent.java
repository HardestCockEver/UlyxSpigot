package org.bukkit.event.inventory;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockExpEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class FurnaceExtractEvent extends BlockExpEvent {
    private final Player player;
    private final ItemStack itemStack;
    private final int itemAmount;

    @Internal
    public FurnaceExtractEvent(@NotNull Player player, @NotNull Block block, @NotNull ItemStack itemStack, int itemAmount, int exp) {
        super(block, exp);
        this.player = player;
        this.itemStack = itemStack;
        this.itemAmount = itemAmount;
    }

    @NotNull
    public Player getPlayer() {
        return this.player;
    }

    @NotNull
    public Material getItemType() {
        return this.itemStack.getType();
    }

    @NotNull
    public ItemStack getItemStack() {
        return this.itemStack.clone();
    }

    public int getItemAmount() {
        return this.itemAmount;
    }
}
