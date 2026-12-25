package org.bukkit.event.player;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerBucketEmptyEvent extends PlayerBucketEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();

    @Deprecated(since = "1.14.4", forRemoval = true)
    @Internal
    public PlayerBucketEmptyEvent(
        @NotNull Player player, @NotNull Block blockClicked, @NotNull BlockFace blockFace, @NotNull Material bucket, @NotNull ItemStack itemInHand
    ) {
        super(player, blockClicked, blockFace, bucket, itemInHand);
    }

    @Deprecated(since = "1.19.2", forRemoval = true)
    @Internal
    public PlayerBucketEmptyEvent(
        @NotNull Player player,
        @NotNull Block block,
        @NotNull Block blockClicked,
        @NotNull BlockFace blockFace,
        @NotNull Material bucket,
        @NotNull ItemStack itemInHand
    ) {
        super(player, block, blockClicked, blockFace, bucket, itemInHand);
    }

    @Internal
    public PlayerBucketEmptyEvent(
        @NotNull Player player,
        @NotNull Block block,
        @NotNull Block blockClicked,
        @NotNull BlockFace blockFace,
        @NotNull Material bucket,
        @NotNull ItemStack itemInHand,
        @NotNull EquipmentSlot hand
    ) {
        super(player, block, blockClicked, blockFace, bucket, itemInHand, hand);
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
