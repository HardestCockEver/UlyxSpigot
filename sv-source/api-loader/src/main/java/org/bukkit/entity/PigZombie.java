package org.bukkit.entity;

import org.jetbrains.annotations.Contract;

public interface PigZombie extends Zombie {
    int getAnger();

    void setAnger(int var1);

    void setAngry(boolean var1);

    boolean isAngry();

    @Contract("-> false")
    @Override
    boolean isConverting();

    @Contract("-> fail")
    @Override
    int getConversionTime();

    @Contract("_ -> fail")
    @Override
    void setConversionTime(int var1);
}
