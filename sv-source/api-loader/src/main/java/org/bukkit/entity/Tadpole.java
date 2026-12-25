package org.bukkit.entity;

public interface Tadpole extends Fish {
    int getAge();

    void setAge(int var1);

    void setAgeLock(boolean var1);

    boolean getAgeLock();
}
