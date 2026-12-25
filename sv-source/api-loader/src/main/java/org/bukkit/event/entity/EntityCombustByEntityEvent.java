package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityCombustByEntityEvent extends EntityCombustEvent {
    private final Entity combuster;

    @Deprecated(since = "1.21", forRemoval = true)
    @Internal
    public EntityCombustByEntityEvent(@NotNull Entity combuster, @NotNull Entity combustee, int duration) {
        this(combuster, combustee, (float)duration);
    }

    @Internal
    public EntityCombustByEntityEvent(@NotNull Entity combuster, @NotNull Entity combustee, float duration) {
        super(combustee, duration);
        this.combuster = combuster;
    }

    @NotNull
    public Entity getCombuster() {
        return this.combuster;
    }
}
