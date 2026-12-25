package com.destroystokyo.paper.event.entity;

import org.bukkit.Location;
import org.bukkit.block.EndGateway;
import org.bukkit.entity.Entity;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class EntityTeleportEndGatewayEvent extends EntityTeleportEvent {
    private final EndGateway gateway;

    @Internal
    public EntityTeleportEndGatewayEvent(Entity entity, Location from, Location to, EndGateway gateway) {
        super(entity, from, to);
        this.gateway = gateway;
    }

    public EndGateway getGateway() {
        return this.gateway;
    }
}
