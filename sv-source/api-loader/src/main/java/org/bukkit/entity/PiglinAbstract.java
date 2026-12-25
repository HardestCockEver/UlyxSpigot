package org.bukkit.entity;

public interface PiglinAbstract extends Monster, Ageable {
    boolean isImmuneToZombification();

    void setImmuneToZombification(boolean var1);

    int getConversionTime();

    void setConversionTime(int var1);

    boolean isConverting();

    @Deprecated(since = "1.16.2")
    boolean isBaby();

    @Deprecated(since = "1.16.2")
    void setBaby(boolean var1);
}
