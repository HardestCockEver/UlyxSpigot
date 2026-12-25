package io.papermc.paper.event.player;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerPickEntityEvent extends PlayerPickItemEvent {
    private final Entity entity;

    @Internal
    public PlayerPickEntityEvent(Player player, Entity entity, boolean includeData, int targetSlot, int sourceSlot) {
        super(player, includeData, targetSlot, sourceSlot);
        this.entity = entity;
    }

    public Entity getEntity() {
        return this.entity;
    }
}
