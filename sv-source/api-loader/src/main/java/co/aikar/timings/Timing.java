package co.aikar.timings;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public interface Timing extends AutoCloseable {
    @NotNull
    Timing startTiming();

    void stopTiming();

    @NotNull
    Timing startTimingIfSync();

    void stopTimingIfSync();

    @Deprecated
    void abort();

    @Nullable
    TimingHandler getTimingHandler();

    @Override
    void close();
}
