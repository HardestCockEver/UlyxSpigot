package org.bukkit;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;

public class Vibration {
    private final Location origin;
    private final Vibration.Destination destination;
    private final int arrivalTime;

    public Vibration(@NotNull Vibration.Destination destination, @NotNull int arrivalTime) {
        this.destination = destination;
        this.arrivalTime = arrivalTime;
        this.origin = new Location(null, 0.0, 0.0, 0.0);
    }

    @Deprecated(forRemoval = true)
    public Vibration(@NotNull Location origin, @NotNull Vibration.Destination destination, int arrivalTime) {
        this.origin = origin;
        this.destination = destination;
        this.arrivalTime = arrivalTime;
    }

    @Deprecated(forRemoval = true)
    @NotNull
    public Location getOrigin() {
        return this.origin;
    }

    @NotNull
    public Vibration.Destination getDestination() {
        return this.destination;
    }

    public int getArrivalTime() {
        return this.arrivalTime;
    }

    public interface Destination {
        public static class BlockDestination implements Vibration.Destination {
            private final Location block;

            public BlockDestination(@NotNull Location block) {
                this.block = block.clone();
            }

            public BlockDestination(@NotNull Block block) {
                this(block.getLocation());
            }

            @NotNull
            public Location getLocation() {
                return this.block.clone();
            }

            @NotNull
            public Block getBlock() {
                return this.block.getBlock();
            }
        }

        public static class EntityDestination implements Vibration.Destination {
            private final Entity entity;

            public EntityDestination(@NotNull Entity entity) {
                this.entity = entity;
            }

            @NotNull
            public Entity getEntity() {
                return this.entity;
            }
        }
    }
}
