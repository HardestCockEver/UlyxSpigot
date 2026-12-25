package org.bukkit.block;

import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.block.structure.UsageMode;
import org.bukkit.entity.LivingEntity;
import org.bukkit.util.BlockVector;
import org.jetbrains.annotations.NotNull;

public interface Structure extends TileState {
    @NotNull
    String getStructureName();

    void setStructureName(@NotNull String var1);

    @NotNull
    String getAuthor();

    void setAuthor(@NotNull String var1);

    void setAuthor(@NotNull LivingEntity var1);

    @NotNull
    BlockVector getRelativePosition();

    void setRelativePosition(@NotNull BlockVector var1);

    @NotNull
    BlockVector getStructureSize();

    void setStructureSize(@NotNull BlockVector var1);

    void setMirror(@NotNull Mirror var1);

    @NotNull
    Mirror getMirror();

    void setRotation(@NotNull StructureRotation var1);

    @NotNull
    StructureRotation getRotation();

    void setUsageMode(@NotNull UsageMode var1);

    @NotNull
    UsageMode getUsageMode();

    void setIgnoreEntities(boolean var1);

    boolean isIgnoreEntities();

    void setShowAir(boolean var1);

    boolean isShowAir();

    void setBoundingBoxVisible(boolean var1);

    boolean isBoundingBoxVisible();

    void setIntegrity(float var1);

    float getIntegrity();

    void setSeed(long var1);

    long getSeed();

    void setMetadata(@NotNull String var1);

    @NotNull
    String getMetadata();
}
