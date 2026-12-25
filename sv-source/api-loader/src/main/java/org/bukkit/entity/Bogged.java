package org.bukkit.entity;

public interface Bogged extends AbstractSkeleton, Shearable, io.papermc.paper.entity.Shearable {
    @Override
    boolean isSheared();

    @Override
    void setSheared(boolean var1);
}
