package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class BlockPlaceEvent extends BlockEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    protected Block placedAgainst;
    protected ItemStack itemInHand;
    protected Player player;
    protected BlockState replacedBlockState;
    protected boolean canBuild;
    protected EquipmentSlot hand;
    protected boolean cancelled;

    @Deprecated(since = "1.9", forRemoval = true)
    @Internal
    public BlockPlaceEvent(
        @NotNull Block placedBlock,
        @NotNull BlockState replacedBlockState,
        @NotNull Block placedAgainst,
        @NotNull ItemStack itemInHand,
        @NotNull Player thePlayer,
        boolean canBuild
    ) {
        this(placedBlock, replacedBlockState, placedAgainst, itemInHand, thePlayer, canBuild, EquipmentSlot.HAND);
    }

    @Internal
    public BlockPlaceEvent(
        @NotNull Block placedBlock,
        @NotNull BlockState replacedBlockState,
        @NotNull Block placedAgainst,
        @NotNull ItemStack itemInHand,
        @NotNull Player thePlayer,
        boolean canBuild,
        @NotNull EquipmentSlot hand
    ) {
        super(placedBlock);
        this.placedAgainst = placedAgainst;
        this.itemInHand = itemInHand;
        this.player = thePlayer;
        this.replacedBlockState = replacedBlockState;
        this.canBuild = canBuild;
        this.hand = hand;
    }

    @NotNull
    public Block getBlockAgainst() {
        return this.placedAgainst;
    }

    @NotNull
    public ItemStack getItemInHand() {
        return this.itemInHand;
    }

    @NotNull
    public Player getPlayer() {
        return this.player;
    }

    @NotNull
    public Block getBlockPlaced() {
        return this.getBlock();
    }

    @NotNull
    public BlockState getBlockReplacedState() {
        return this.replacedBlockState;
    }

    public boolean canBuild() {
        return this.canBuild;
    }

    public void setBuild(boolean canBuild) {
        this.canBuild = canBuild;
    }

    @NotNull
    public EquipmentSlot getHand() {
        return this.hand;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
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
