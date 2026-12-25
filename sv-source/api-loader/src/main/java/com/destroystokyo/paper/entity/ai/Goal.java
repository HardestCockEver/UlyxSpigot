package com.destroystokyo.paper.entity.ai;

import java.util.EnumSet;
import org.bukkit.entity.Mob;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Goal<T extends Mob> {
    boolean shouldActivate();

    default boolean shouldStayActive() {
        return this.shouldActivate();
    }

    default void start() {
    }

    default void stop() {
    }

    default void tick() {
    }

    GoalKey<T> getKey();

    EnumSet<GoalType> getTypes();
}
