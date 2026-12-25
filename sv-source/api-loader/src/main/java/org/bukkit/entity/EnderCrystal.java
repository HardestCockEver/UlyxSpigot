package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

public interface EnderCrystal extends Entity {
    boolean isShowingBottom();

    void setShowingBottom(boolean var1);

    @Nullable
    Location getBeamTarget();

    void setBeamTarget(@Nullable Location var1);
}
