package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface ComplexEntityPart extends Entity {
    @NotNull
    ComplexLivingEntity getParent();
}
