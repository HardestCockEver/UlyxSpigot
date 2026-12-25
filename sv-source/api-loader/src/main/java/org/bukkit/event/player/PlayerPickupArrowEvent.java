package org.bukkit.event.player;

import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerPickupArrowEvent extends PlayerPickupItemEvent {
    private final AbstractArrow arrow;

    @Internal
    public PlayerPickupArrowEvent(@NotNull Player player, @NotNull Item item, @NotNull AbstractArrow arrow) {
        super(player, item, 0);
        this.arrow = arrow;
    }

    @NotNull
    public AbstractArrow getArrow() {
        return this.arrow;
    }
}
