package org.ulyxspigot.ulyxspigot.async;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/** Tick-thread only. Holds a cursor and a time estimate, never a player reference. */
public final class PlayerSaveBudget {
    private int cursor;
    private long estimatedNanos;

    public <T> void run(List<T> players, int maximum, long budget, Predicate<T> due,
                        Consumer<T> save, LongSupplier clock) {
        int remaining = players.size();
        if (remaining == 0) {
            cursor = 0;
            estimatedNanos = 0;
            return;
        }
        long start = clock.getAsLong();
        int completed = 0;
        while (remaining-- > 0 && !players.isEmpty()) {
            if (cursor >= players.size()) cursor = 0;
            T player = players.get(cursor);
            if (!due.test(player)) {
                cursor++;
                continue;
            }
            long before = clock.getAsLong();
            // Leave the cursor on this player if the next snapshot is unlikely to fit.
            if (completed > 0 && budget - (before - start) < estimatedNanos) return;
            cursor++;
            save.accept(player);
            long after = clock.getAsLong();
            long cost = after - before;
            estimatedNanos = estimatedNanos == 0 ? cost : estimatedNanos + (cost - estimatedNanos) / 4;
            if (++completed >= maximum || after - start >= budget) return;
        }
    }
}
