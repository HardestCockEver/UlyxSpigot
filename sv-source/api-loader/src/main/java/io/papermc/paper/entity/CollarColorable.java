package io.papermc.paper.entity;

import org.bukkit.DyeColor;
import org.bukkit.entity.LivingEntity;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface CollarColorable extends LivingEntity {
    DyeColor getCollarColor();

    void setCollarColor(DyeColor var1);
}
