package org.ulyxspigot.ulyxspigot.util;

import java.util.AbstractSet;
import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.jspecify.annotations.Nullable;

/**
 * Priority-sorted set of {@link WrappedGoal} entries using identity equality.
 * Equal-priority goals are inserted at the end of their priority run to preserve Vanilla FIFO order.
 */
public final class BinaryGoalSet extends AbstractSet<WrappedGoal> {
    private static final WrappedGoal[] EMPTY_ARRAY = {};
    private static final int DEFAULT_CAPACITY = 4;

    private @Nullable WrappedGoal[] a;
    private int size;

    public BinaryGoalSet() {
        this.a = EMPTY_ARRAY;
    }

    @Override
    public int size() {
        return this.size;
    }

    @Override
    public void clear() {
        Arrays.fill(this.a, 0, this.size, null);
        this.size = 0;
    }

    @Override
    public boolean isEmpty() {
        return this.size == 0;
    }

    @Override
    public boolean add(final WrappedGoal goal) {
        Objects.requireNonNull(goal);

        final int priority = goal.getPriority();
        int left = 0;
        int right = this.size;

        while (left < right) {
            final int mid = (left + right) >>> 1;
            if (Objects.requireNonNull(this.a[mid]).getPriority() < priority) {
                left = mid + 1;
            } else {
                right = mid;
            }
        }

        int gap = left;
        while (gap < this.size && Objects.requireNonNull(this.a[gap]).getPriority() == priority) {
            if (this.a[gap] == goal) {
                return false;
            }
            gap++;
        }

        if (this.size == this.a.length) {
            grow();
        }

        if (gap < this.size) {
            System.arraycopy(this.a, gap, this.a, gap + 1, this.size - gap);
        }
        this.a[gap] = goal;
        this.size++;
        return true;
    }

    @Override
    public boolean remove(final Object obj) {
        if (!(obj instanceof final WrappedGoal goal)) {
            return false;
        }

        final int priority = goal.getPriority();
        int left = 0;
        int right = this.size;

        while (left < right) {
            final int mid = (left + right) >>> 1;
            if (Objects.requireNonNull(this.a[mid]).getPriority() < priority) {
                left = mid + 1;
            } else {
                right = mid;
            }
        }

        int gap = -1;
        for (int i = left; i < this.size && Objects.requireNonNull(this.a[i]).getPriority() == priority; i++) {
            if (this.a[i] == goal) {
                gap = i;
                break;
            }
        }

        if (gap == -1) {
            return false;
        }

        if (gap < this.size - 1) {
            System.arraycopy(this.a, gap + 1, this.a, gap, this.size - gap - 1);
        }

        this.size--;
        this.a[this.size] = null;
        return true;
    }

    @Override
    public boolean removeIf(final Predicate<? super WrappedGoal> filter) {
        Objects.requireNonNull(filter);

        boolean removed = false;
        for (int i = this.size - 1; i >= 0; i--) {
            final WrappedGoal e = Objects.requireNonNull(this.a[i]);
            if (!filter.test(e)) {
                continue;
            }
            if (i < this.size - 1) {
                System.arraycopy(this.a, i + 1, this.a, i, this.size - i - 1);
            }
            this.size--;
            this.a[this.size] = null;
            removed = true;
        }
        return removed;
    }

    @Override
    public boolean contains(final Object obj) {
        if (!(obj instanceof final WrappedGoal goal)) {
            return false;
        }

        final int priority = goal.getPriority();
        int left = 0;
        int right = this.size;

        while (left < right) {
            final int mid = (left + right) >>> 1;
            if (Objects.requireNonNull(this.a[mid]).getPriority() < priority) {
                left = mid + 1;
            } else {
                right = mid;
            }
        }

        for (int i = left; i < this.size && Objects.requireNonNull(this.a[i]).getPriority() == priority; i++) {
            if (this.a[i] == goal) {
                return true;
            }
        }

        return false;
    }

    private void grow() {
        final int capacity = (this.a.length == 0) ? DEFAULT_CAPACITY : this.a.length + (this.a.length >> 1);
        final WrappedGoal[] newArray = new WrappedGoal[capacity];
        System.arraycopy(this.a, 0, newArray, 0, this.size);
        this.a = newArray;
    }

    @Override
    public Iterator<WrappedGoal> iterator() {
        return new Iterator<>() {
            private int cursor = 0;
            private int last = -1;

            @Override
            public boolean hasNext() {
                return this.cursor < BinaryGoalSet.this.size;
            }

            @Override
            public WrappedGoal next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                this.last = this.cursor;
                return Objects.requireNonNull(BinaryGoalSet.this.a[this.cursor++]);
            }

            @Override
            public void remove() {
                if (this.last == -1) {
                    throw new IllegalStateException();
                }
                System.arraycopy(
                    BinaryGoalSet.this.a,
                    this.last + 1,
                    BinaryGoalSet.this.a,
                    this.last,
                    BinaryGoalSet.this.size - this.last - 1
                );
                BinaryGoalSet.this.size--;
                BinaryGoalSet.this.a[BinaryGoalSet.this.size] = null;
                this.cursor = this.last;
                this.last = -1;
            }
        };
    }

    @Override
    public int hashCode() {
        int result = 0;
        for (int i = 0, j = this.size; i < j; i++) {
            final WrappedGoal e = this.a[i];
            result += e == null ? 0 : e.hashCode();
        }
        return result;
    }

    public @Nullable WrappedGoal[] elements() {
        return this.a;
    }
}
