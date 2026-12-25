package co.aikar.timings;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public final class NullTimingHandler implements Timing {
    public static final Timing NULL = new NullTimingHandler();

    @NotNull
    @Override
    public Timing startTiming() {
        return this;
    }

    @Override
    public void stopTiming() {
    }

    @NotNull
    @Override
    public Timing startTimingIfSync() {
        return this;
    }

    @Override
    public void stopTimingIfSync() {
    }

    @Override
    public void abort() {
    }

    @Nullable
    @Override
    public TimingHandler getTimingHandler() {
        return null;
    }

    @Override
    public void close() {
    }
}
