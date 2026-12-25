package org.bukkit.event.entity;

import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityBreakDoorEvent extends EntityChangeBlockEvent {
    @Internal
    public EntityBreakDoorEvent(@NotNull LivingEntity entity, @NotNull Block targetBlock, @NotNull BlockData to) {
        super(entity, targetBlock, to);
    }

    @NotNull
    public LivingEntity getEntity() {
        return (LivingEntity)this.entity;
    }
}
