package org.bukkit.entity;

import io.papermc.paper.entity.Frictional;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.material.MaterialData;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Minecart extends Vehicle, Frictional {
    void setDamage(double var1);

    double getDamage();

    double getMaxSpeed();

    void setMaxSpeed(double var1);

    boolean isSlowWhenEmpty();

    void setSlowWhenEmpty(boolean var1);

    @NotNull
    Vector getFlyingVelocityMod();

    void setFlyingVelocityMod(@NotNull Vector var1);

    @NotNull
    Vector getDerailedVelocityMod();

    void setDerailedVelocityMod(@NotNull Vector var1);

    @Deprecated(forRemoval = true, since = "1.13")
    void setDisplayBlock(@Nullable MaterialData var1);

    @Deprecated(forRemoval = true, since = "1.13")
    @NotNull
    MaterialData getDisplayBlock();

    void setDisplayBlockData(@Nullable BlockData var1);

    @NotNull
    BlockData getDisplayBlockData();

    void setDisplayBlockOffset(int var1);

    int getDisplayBlockOffset();

    @NotNull
    Material getMinecartMaterial();
}
