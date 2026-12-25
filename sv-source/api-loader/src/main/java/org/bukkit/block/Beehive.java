package org.bukkit.block;

import org.bukkit.Location;
import org.bukkit.entity.Bee;
import org.jetbrains.annotations.Nullable;

public interface Beehive extends EntityBlockStorage<Bee> {
    @Nullable
    Location getFlower();

    void setFlower(@Nullable Location var1);

    boolean isSedated();
}
