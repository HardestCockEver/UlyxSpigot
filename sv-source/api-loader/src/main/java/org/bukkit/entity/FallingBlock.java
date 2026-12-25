package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface FallingBlock extends Entity {
    @Deprecated(since = "1.6.2")
    @NotNull
    Material getMaterial();

    @NotNull
    BlockData getBlockData();

    void setBlockData(@NotNull BlockData var1);

    @NotNull
    BlockState getBlockState();

    void setBlockState(@NotNull BlockState var1);

    boolean getDropItem();

    void setDropItem(boolean var1);

    boolean getCancelDrop();

    void setCancelDrop(boolean var1);

    boolean canHurtEntities();

    void setHurtEntities(boolean var1);

    float getDamagePerBlock();

    void setDamagePerBlock(float var1);

    int getMaxDamage();

    void setMaxDamage(int var1);

    @Deprecated
    default Location getSourceLoc() {
        return this.getOrigin();
    }

    boolean doesAutoExpire();

    void shouldAutoExpire(boolean var1);
}
