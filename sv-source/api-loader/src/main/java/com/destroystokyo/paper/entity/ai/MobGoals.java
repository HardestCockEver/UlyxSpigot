package com.destroystokyo.paper.entity.ai;

import java.util.Collection;
import org.bukkit.entity.Mob;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface MobGoals {
    <T extends Mob> void addGoal(T var1, int var2, Goal<T> var3);

    <T extends Mob> void removeGoal(T var1, Goal<T> var2);

    <T extends Mob> void removeAllGoals(T var1);

    <T extends Mob> void removeAllGoals(T var1, GoalType var2);

    <T extends Mob> void removeGoal(T var1, GoalKey<T> var2);

    <T extends Mob> boolean hasGoal(T var1, GoalKey<T> var2);

    <T extends Mob> @Nullable Goal<T> getGoal(T var1, GoalKey<T> var2);

    <T extends Mob> Collection<Goal<T>> getGoals(T var1, GoalKey<T> var2);

    <T extends Mob> Collection<Goal<T>> getAllGoals(T var1);

    <T extends Mob> Collection<Goal<T>> getAllGoals(T var1, GoalType var2);

    <T extends Mob> Collection<Goal<T>> getAllGoalsWithout(T var1, GoalType var2);

    <T extends Mob> Collection<Goal<T>> getRunningGoals(T var1);

    <T extends Mob> Collection<Goal<T>> getRunningGoals(T var1, GoalType var2);

    <T extends Mob> Collection<Goal<T>> getRunningGoalsWithout(T var1, GoalType var2);
}
