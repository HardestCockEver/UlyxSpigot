package org.bukkit.event.player;

import org.bukkit.Warning;
import org.bukkit.entity.Fish;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(since = "1.16.5")
@Warning
public class PlayerBucketFishEvent extends PlayerBucketEntityEvent {
    @Internal
    public PlayerBucketFishEvent(
        @NotNull Player player, @NotNull Fish fish, @NotNull ItemStack waterBucket, @NotNull ItemStack fishBucket, @NotNull EquipmentSlot hand
    ) {
        super(player, fish, waterBucket, fishBucket, hand);
    }

    @NotNull
    public Fish getEntity() {
        return (Fish)this.entity;
    }

    @Deprecated(since = "1.16.5")
    @NotNull
    public ItemStack getWaterBucket() {
        return this.getOriginalBucket();
    }

    @Deprecated(since = "1.16.5")
    @NotNull
    public ItemStack getFishBucket() {
        return this.getEntityBucket();
    }
}
