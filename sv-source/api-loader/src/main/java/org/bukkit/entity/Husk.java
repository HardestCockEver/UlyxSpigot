package org.bukkit.entity;

public interface Husk extends Zombie {
    @Override
    boolean isConverting();

    @Override
    int getConversionTime();

    @Override
    void setConversionTime(int var1);
}
