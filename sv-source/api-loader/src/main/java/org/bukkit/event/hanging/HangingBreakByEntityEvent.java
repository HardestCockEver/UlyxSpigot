package org.bukkit.event.hanging;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Hanging;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class HangingBreakByEntityEvent extends HangingBreakEvent {
    private final Entity remover;

    @Internal
    public HangingBreakByEntityEvent(@NotNull Hanging hanging, @NotNull Entity remover) {
        this(hanging, remover, HangingBreakEvent.RemoveCause.ENTITY);
    }

    @Internal
    public HangingBreakByEntityEvent(@NotNull Hanging hanging, @NotNull Entity remover, @NotNull HangingBreakEvent.RemoveCause cause) {
        super(hanging, cause);
        this.remover = remover;
    }

    @NotNull
    public Entity getRemover() {
        return this.remover;
    }
}
