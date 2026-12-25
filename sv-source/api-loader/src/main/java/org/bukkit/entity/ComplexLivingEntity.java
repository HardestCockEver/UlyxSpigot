package org.bukkit.entity;

import java.util.Set;
import org.jetbrains.annotations.NotNull;

public interface ComplexLivingEntity extends LivingEntity {
    @NotNull
    Set<ComplexEntityPart> getParts();
}
