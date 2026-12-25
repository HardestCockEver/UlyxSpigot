package org.bukkit.event.entity;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityCombustByBlockEvent extends EntityCombustEvent {
    private final Block combuster;

    @Deprecated(since = "1.21", forRemoval = true)
    @Internal
    public EntityCombustByBlockEvent(@Nullable Block combuster, @NotNull Entity combustee, int duration) {
        this(combuster, combustee, (float)duration);
    }

    @Internal
    public EntityCombustByBlockEvent(@Nullable Block combuster, @NotNull Entity combustee, float duration) {
        super(combustee, duration);
        this.combuster = combuster;
    }

    @Nullable
    public Block getCombuster() {
        return this.combuster;
    }
}
