package io.papermc.paper.entity;

public sealed interface TeleportFlag permits TeleportFlag.EntityState, TeleportFlag.Relative {
    @Deprecated(since = "1.21.10", forRemoval = true)
    public static enum EntityState implements TeleportFlag {
        @Deprecated(since = "1.21.10", forRemoval = true)
        RETAIN_PASSENGERS,
        @Deprecated(since = "1.21.10", forRemoval = true)
        RETAIN_VEHICLE,
        @Deprecated(since = "1.21.10", forRemoval = true)
        RETAIN_OPEN_INVENTORY;
    }

    public static enum Relative implements TeleportFlag {
        VELOCITY_X,
        VELOCITY_Y,
        VELOCITY_Z,
        VELOCITY_ROTATION;

        @Deprecated(since = "1.21.3", forRemoval = true)
        public static final TeleportFlag.Relative X = VELOCITY_X;
        @Deprecated(since = "1.21.3", forRemoval = true)
        public static final TeleportFlag.Relative Y = VELOCITY_Y;
        @Deprecated(since = "1.21.3", forRemoval = true)
        public static final TeleportFlag.Relative Z = VELOCITY_Z;
        @Deprecated(since = "1.21.3", forRemoval = true)
        public static final TeleportFlag.Relative YAW = VELOCITY_ROTATION;
        @Deprecated(since = "1.21.3", forRemoval = true)
        public static final TeleportFlag.Relative PITCH = VELOCITY_ROTATION;
    }
}
