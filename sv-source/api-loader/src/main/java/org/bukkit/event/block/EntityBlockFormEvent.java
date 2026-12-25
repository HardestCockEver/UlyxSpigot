package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityBlockFormEvent extends BlockFormEvent {
    private final Entity entity;

    @Internal
    public EntityBlockFormEvent(@NotNull Entity entity, @NotNull Block block, @NotNull BlockState blockstate) {
        super(block, blockstate);
        this.entity = entity;
    }

    @NotNull
    public Entity getEntity() {
        return this.entity;
    }
}
