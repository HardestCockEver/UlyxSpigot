package org.bukkit.entity;

import com.destroystokyo.paper.entity.RangedEntity;

public interface Snowman extends Golem, RangedEntity, io.papermc.paper.entity.Shearable {
    boolean isDerp();

    void setDerp(boolean var1);
}
