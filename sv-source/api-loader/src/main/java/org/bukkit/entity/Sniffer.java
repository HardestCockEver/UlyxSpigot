package org.bukkit.entity;

import java.util.Collection;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Sniffer extends Animals {
    @NotNull
    Collection<Location> getExploredLocations();

    void removeExploredLocation(@NotNull Location var1);

    void addExploredLocation(@NotNull Location var1);

    @NotNull
    Sniffer.State getState();

    void setState(@NotNull Sniffer.State var1);

    @Nullable
    Location findPossibleDigLocation();

    boolean canDig();

    public static enum State {
        IDLING,
        FEELING_HAPPY,
        SCENTING,
        SNIFFING,
        SEARCHING,
        DIGGING,
        RISING;
    }
}
