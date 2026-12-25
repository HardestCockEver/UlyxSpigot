package org.bukkit.util;

import org.bukkit.entity.Entity;
import org.bukkit.generator.LimitedRegion;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

@FunctionalInterface
@Experimental
public interface EntityTransformer {
    boolean transform(@NotNull LimitedRegion var1, int var2, int var3, int var4, @NotNull Entity var5, boolean var6);
}
