package org.bukkit.structure;

import java.util.Collection;
import java.util.List;
import java.util.Random;
import org.bukkit.Location;
import org.bukkit.RegionAccessor;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.util.BlockTransformer;
import org.bukkit.util.BlockVector;
import org.bukkit.util.EntityTransformer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface Structure extends PersistentDataHolder {
    @NotNull
    BlockVector getSize();

    @NotNull
    List<Palette> getPalettes();

    int getPaletteCount();

    @NotNull
    List<Entity> getEntities();

    int getEntityCount();

    void place(@NotNull Location var1, boolean var2, @NotNull StructureRotation var3, @NotNull Mirror var4, int var5, float var6, @NotNull Random var7);

    @Experimental
    void place(
        @NotNull Location var1,
        boolean var2,
        @NotNull StructureRotation var3,
        @NotNull Mirror var4,
        int var5,
        float var6,
        @NotNull Random var7,
        @NotNull Collection<BlockTransformer> var8,
        @NotNull Collection<EntityTransformer> var9
    );

    void place(
        @NotNull RegionAccessor var1,
        @NotNull BlockVector var2,
        boolean var3,
        @NotNull StructureRotation var4,
        @NotNull Mirror var5,
        int var6,
        float var7,
        @NotNull Random var8
    );

    @Experimental
    void place(
        @NotNull RegionAccessor var1,
        @NotNull BlockVector var2,
        boolean var3,
        @NotNull StructureRotation var4,
        @NotNull Mirror var5,
        int var6,
        float var7,
        @NotNull Random var8,
        @NotNull Collection<BlockTransformer> var9,
        @NotNull Collection<EntityTransformer> var10
    );

    void fill(@NotNull Location var1, @NotNull Location var2, boolean var3);

    void fill(@NotNull Location var1, @NotNull BlockVector var2, boolean var3);
}
