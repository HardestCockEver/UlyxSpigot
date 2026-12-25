package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface EnderDragonPart extends ComplexEntityPart, Damageable {
    @NotNull
    EnderDragon getParent();
}
