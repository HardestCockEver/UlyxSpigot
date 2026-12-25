package org.bukkit.entity;

public interface Hoglin extends Animals, Enemy {
    boolean isImmuneToZombification();

    void setImmuneToZombification(boolean var1);

    boolean isAbleToBeHunted();

    void setIsAbleToBeHunted(boolean var1);

    int getConversionTime();

    void setConversionTime(int var1);

    boolean isConverting();
}
