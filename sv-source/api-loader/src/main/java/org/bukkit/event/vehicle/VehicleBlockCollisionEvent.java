package org.bukkit.event.vehicle;

import org.bukkit.block.Block;
import org.bukkit.entity.Vehicle;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class VehicleBlockCollisionEvent extends VehicleCollisionEvent {
    private final Block block;
    private final Vector velocity;

    @Deprecated(forRemoval = true)
    @Internal
    public VehicleBlockCollisionEvent(@NotNull Vehicle vehicle, @NotNull Block block) {
        this(vehicle, block, vehicle.getVelocity());
    }

    @Internal
    public VehicleBlockCollisionEvent(@NotNull Vehicle vehicle, @NotNull Block block, @NotNull Vector velocity) {
        super(vehicle);
        this.block = block;
        this.velocity = velocity;
    }

    @NotNull
    public Block getBlock() {
        return this.block;
    }

    @NotNull
    public Vector getVelocity() {
        return this.velocity.clone();
    }
}
