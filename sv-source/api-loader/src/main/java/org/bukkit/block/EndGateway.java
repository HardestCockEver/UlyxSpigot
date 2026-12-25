package org.bukkit.block;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface EndGateway extends TileState {
    @Nullable
    Location getExitLocation();

    void setExitLocation(@Nullable Location var1);

    boolean isExactTeleport();

    void setExactTeleport(boolean var1);

    long getAge();

    void setAge(long var1);
}
