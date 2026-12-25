package org.bukkit.entity;

public interface SkeletonHorse extends AbstractHorse {
    boolean isTrapped();

    void setTrapped(boolean var1);

    int getTrapTime();

    void setTrapTime(int var1);

    @Deprecated
    default boolean isTrap() {
        return this.isTrapped();
    }

    @Deprecated
    default void setTrap(boolean trap) {
        this.setTrapped(trap);
    }
}
