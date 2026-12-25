package io.papermc.paper.event.entity;

import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class EntityLoadCrossbowEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ItemStack crossbow;
    private final EquipmentSlot hand;
    private boolean consumeItem = true;
    private boolean cancelled;

    @Internal
    public EntityLoadCrossbowEvent(LivingEntity entity, ItemStack crossbow, EquipmentSlot hand) {
        super(entity);
        this.crossbow = crossbow;
        this.hand = hand;
    }

    public LivingEntity getEntity() {
        return (LivingEntity)super.getEntity();
    }

    public ItemStack getCrossbow() {
        return this.crossbow;
    }

    public EquipmentSlot getHand() {
        return this.hand;
    }

    public boolean shouldConsumeItem() {
        return this.consumeItem;
    }

    public void setConsumeItem(boolean consume) {
        this.consumeItem = consume;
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
}
