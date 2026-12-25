package com.destroystokyo.paper.event.block;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public class AnvilDamagedEvent extends InventoryEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private AnvilDamagedEvent.DamageState damageState;
    private boolean cancelled;

    @Internal
    public AnvilDamagedEvent(InventoryView inventory, @Nullable BlockData blockData) {
        super(inventory);
        this.damageState = AnvilDamagedEvent.DamageState.getState(blockData);
    }

    public AnvilInventory getInventory() {
        return (AnvilInventory)super.getInventory();
    }

    public AnvilDamagedEvent.DamageState getDamageState() {
        return this.damageState;
    }

    public void setDamageState(AnvilDamagedEvent.DamageState damageState) {
        this.damageState = damageState;
    }

    public boolean isBreaking() {
        return this.damageState == AnvilDamagedEvent.DamageState.BROKEN;
    }

    public void setBreaking(boolean breaking) {
        if (breaking) {
            this.damageState = AnvilDamagedEvent.DamageState.BROKEN;
        } else if (this.damageState == AnvilDamagedEvent.DamageState.BROKEN) {
            this.damageState = AnvilDamagedEvent.DamageState.DAMAGED;
        }
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    public static enum DamageState {
        FULL(Material.ANVIL),
        CHIPPED(Material.CHIPPED_ANVIL),
        DAMAGED(Material.DAMAGED_ANVIL),
        BROKEN(Material.AIR);

        private final Material material;

        private DamageState(final Material material) {
            this.material = material;
        }

        public Material getMaterial() {
            return this.material;
        }

        public static AnvilDamagedEvent.DamageState getState(@Nullable BlockData blockData) {
            return blockData == null ? BROKEN : getState(blockData.getMaterial());
        }

        public static AnvilDamagedEvent.DamageState getState(@Nullable Material material) {
            if (material == null) {
                return BROKEN;
            } else {
                for (AnvilDamagedEvent.DamageState state : values()) {
                    if (state.getMaterial() == material) {
                        return state;
                    }
                }

                throw new IllegalArgumentException("Material is not an anvil state");
            }
        }
    }
}
