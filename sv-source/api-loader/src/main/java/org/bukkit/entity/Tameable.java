package org.bukkit.entity;

import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public interface Tameable extends Animals {
    boolean isTamed();

    void setTamed(boolean var1);

    @Nullable
    UUID getOwnerUniqueId();

    @Nullable
    AnimalTamer getOwner();

    void setOwner(@Nullable AnimalTamer var1);
}
