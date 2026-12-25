package com.destroystokyo.paper.entity.ai;

import java.util.Objects;
import java.util.StringJoiner;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Mob;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class GoalKey<T extends Mob> {
    private final Class<T> type;
    private final NamespacedKey key;

    private GoalKey(Class<T> type, NamespacedKey key) {
        this.type = type;
        this.key = key;
    }

    public Class<T> getEntityClass() {
        return this.type;
    }

    public NamespacedKey getNamespacedKey() {
        return this.key;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        } else if (o != null && this.getClass() == o.getClass()) {
            GoalKey<?> goalKey = (GoalKey<?>)o;
            return Objects.equals(this.type, goalKey.type) && Objects.equals(this.key, goalKey.key);
        } else {
            return false;
        }
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.type, this.key);
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", GoalKey.class.getSimpleName() + "[", "]").add("type=" + this.type).add("key=" + this.key).toString();
    }

    public static <A extends Mob> GoalKey<A> of(Class<A> type, NamespacedKey key) {
        return new GoalKey<>(type, key);
    }
}
