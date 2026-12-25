package org.bukkit.entity;

public interface Ageable extends Creature {
    int getAge();

    void setAge(int var1);

    @Deprecated(since = "1.16.2")
    void setAgeLock(boolean var1);

    @Deprecated(since = "1.16.2")
    boolean getAgeLock();

    void setBaby();

    void setAdult();

    boolean isAdult();

    @Deprecated(since = "1.16.2")
    boolean canBreed();

    @Deprecated(since = "1.16.2")
    void setBreed(boolean var1);
}
