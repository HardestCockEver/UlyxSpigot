package org.bukkit.entity;

public interface Zoglin extends Monster, Ageable {
    @Deprecated(since = "1.6.2")
    boolean isBaby();

    @Deprecated(since = "1.16.2")
    void setBaby(boolean var1);
}
