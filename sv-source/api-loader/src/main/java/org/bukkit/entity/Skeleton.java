package org.bukkit.entity;

public interface Skeleton extends AbstractSkeleton {
    boolean isConverting();

    int getConversionTime();

    void setConversionTime(int var1);

    int inPowderedSnowTime();

    @Deprecated(since = "1.11")
    public static enum SkeletonType {
        NORMAL,
        WITHER,
        STRAY,
        BOGGED,
        PARCHED;
    }
}
