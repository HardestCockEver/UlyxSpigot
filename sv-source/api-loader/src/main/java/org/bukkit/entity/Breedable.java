package org.bukkit.entity;

public interface Breedable extends Ageable {
    @Override
    void setAgeLock(boolean var1);

    @Override
    boolean getAgeLock();

    @Override
    boolean canBreed();

    @Override
    void setBreed(boolean var1);
}
