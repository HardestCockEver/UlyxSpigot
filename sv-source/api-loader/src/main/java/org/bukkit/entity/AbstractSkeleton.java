package org.bukkit.entity;

import com.destroystokyo.paper.entity.RangedEntity;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

public interface AbstractSkeleton extends Monster, RangedEntity {
    @Deprecated(since = "1.17", forRemoval = true)
    @NotNull
    Skeleton.SkeletonType getSkeletonType();

    @Deprecated(since = "1.17", forRemoval = true)
    @Contract("_ -> fail")
    void setSkeletonType(Skeleton.SkeletonType var1);

    boolean shouldBurnInDay();

    void setShouldBurnInDay(boolean var1);
}
