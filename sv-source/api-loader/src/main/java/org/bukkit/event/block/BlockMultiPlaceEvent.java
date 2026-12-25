package org.bukkit.event.block;

import com.google.common.collect.ImmutableList;
import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class BlockMultiPlaceEvent extends BlockPlaceEvent {
    private final List<BlockState> states;

    @Deprecated(forRemoval = true)
    @Internal
    public BlockMultiPlaceEvent(
        @NotNull List<BlockState> states, @NotNull Block clicked, @NotNull ItemStack itemInHand, @NotNull Player thePlayer, boolean canBuild
    ) {
        this(states, clicked, itemInHand, thePlayer, canBuild, EquipmentSlot.HAND);
    }

    @Internal
    public BlockMultiPlaceEvent(
        @NotNull List<BlockState> states,
        @NotNull Block clicked,
        @NotNull ItemStack itemInHand,
        @NotNull Player thePlayer,
        boolean canBuild,
        @NotNull EquipmentSlot hand
    ) {
        super(states.get(0).getBlock(), states.get(0), clicked, itemInHand, thePlayer, canBuild, hand);
        this.states = ImmutableList.copyOf(states);
    }

    @NotNull
    public List<BlockState> getReplacedBlockStates() {
        return this.states;
    }
}
