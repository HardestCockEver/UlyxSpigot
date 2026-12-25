package org.bukkit.util;

import org.bukkit.block.BlockState;
import org.bukkit.generator.LimitedRegion;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

@FunctionalInterface
@Experimental
public interface BlockTransformer {
    @NotNull
    BlockState transform(
        @NotNull LimitedRegion var1, int var2, int var3, int var4, @NotNull BlockState var5, @NotNull BlockTransformer.TransformationState var6
    );

    public interface TransformationState {
        @NotNull
        BlockState getOriginal();

        @NotNull
        BlockState getWorld();
    }
}
