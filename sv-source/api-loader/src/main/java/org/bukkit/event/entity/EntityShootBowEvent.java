package org.bukkit.event.entity;

import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityShootBowEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final ItemStack bow;
    private final ItemStack consumable;
    private Entity projectile;
    private final EquipmentSlot hand;
    private final float force;
    private boolean consumeItem;
    private boolean cancelled;

    @Deprecated(forRemoval = true)
    @Internal
    public EntityShootBowEvent(@NotNull LivingEntity shooter, @Nullable ItemStack bow, @NotNull Entity projectile, float force) {
        this(shooter, bow, new ItemStack(Material.AIR), projectile, force);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public EntityShootBowEvent(@NotNull LivingEntity shooter, @Nullable ItemStack bow, @NotNull ItemStack arrowItem, @NotNull Entity projectile, float force) {
        this(shooter, bow, arrowItem, projectile, EquipmentSlot.HAND, force, true);
    }

    @Internal
    public EntityShootBowEvent(
        @NotNull LivingEntity shooter,
        @Nullable ItemStack bow,
        @Nullable ItemStack consumable,
        @NotNull Entity projectile,
        @NotNull EquipmentSlot hand,
        float force,
        boolean consumeItem
    ) {
        super(shooter);
        this.bow = bow;
        this.consumable = consumable;
        this.projectile = projectile;
        this.hand = hand;
        this.force = force;
        this.consumeItem = consumeItem;
    }

    @NotNull
    public LivingEntity getEntity() {
        return (LivingEntity)this.entity;
    }

    @Nullable
    public ItemStack getBow() {
        return this.bow;
    }

    @Nullable
    public ItemStack getConsumable() {
        return this.consumable;
    }

    @NotNull
    public Entity getProjectile() {
        return this.projectile;
    }

    public void setProjectile(@NotNull Entity projectile) {
        this.projectile = projectile;
    }

    @NotNull
    public EquipmentSlot getHand() {
        return this.hand;
    }

    public float getForce() {
        return this.force;
    }

    @Deprecated(since = "1.20.5")
    public void setConsumeItem(boolean consumeItem) {
        this.consumeItem = consumeItem;
    }

    public boolean shouldConsumeItem() {
        return this.consumeItem;
    }

    @Deprecated
    @Nullable
    public ItemStack getArrowItem() {
        return this.getConsumable();
    }

    @Deprecated
    public void setConsumeArrow(boolean consumeArrow) {
        this.setConsumeItem(consumeArrow);
    }

    @Deprecated
    public boolean getConsumeArrow() {
        return this.shouldConsumeItem();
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
