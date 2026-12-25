package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Allay extends Creature, InventoryHolder {
    boolean canDuplicate();

    void setCanDuplicate(boolean var1);

    long getDuplicationCooldown();

    void setDuplicationCooldown(long var1);

    void resetDuplicationCooldown();

    boolean isDancing();

    void startDancing(@NotNull Location var1);

    void startDancing();

    void stopDancing();

    @Nullable
    Allay duplicateAllay();

    @Nullable
    Location getJukebox();
}
