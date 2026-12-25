package org.bukkit;

import com.google.common.base.Preconditions;
import io.papermc.paper.util.Tick;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

public interface WorldBorder {
    @Nullable
    World getWorld();

    void reset();

    double getSize();

    void setSize(double var1);

    void changeSize(double var1, @Range(from = 0L, to = 2147483647L) long var3);

    @Deprecated(since = "1.21.11", forRemoval = true)
    default void setSize(double newSize, long seconds) {
        this.changeSize(Math.clamp(newSize, 1.0, this.getMaxSize()), Tick.tick().fromDuration(Duration.ofSeconds(seconds)));
    }

    @Deprecated(since = "1.21.11", forRemoval = true)
    default void setSize(double newSize, @NotNull TimeUnit unit, @NonNegative long time) {
        Preconditions.checkArgument(unit != null, "TimeUnit cannot be null.");
        this.changeSize(newSize, Tick.tick().fromDuration(Duration.of(time, unit.toChronoUnit())));
    }

    @NotNull
    Location getCenter();

    void setCenter(double var1, double var3);

    void setCenter(@NotNull Location var1);

    double getDamageBuffer();

    void setDamageBuffer(double var1);

    double getDamageAmount();

    void setDamageAmount(double var1);

    @Deprecated(since = "1.21.11", forRemoval = true)
    default @NonNegative int getWarningTime() {
        return (int)Tick.of(this.getWarningTimeTicks()).toSeconds();
    }

    @Deprecated(since = "1.21.11", forRemoval = true)
    default void setWarningTime(@NonNegative int seconds) {
        Preconditions.checkArgument(seconds >= 0, "seconds cannot be lower than 0");
        this.setWarningTimeTicks(Tick.tick().fromDuration(Duration.ofSeconds(seconds)));
    }

    @NonNegative int getWarningTimeTicks();

    void setWarningTimeTicks(@NonNegative int var1);

    int getWarningDistance();

    void setWarningDistance(int var1);

    boolean isInside(@NotNull Location var1);

    double getMaxSize();

    double getMaxCenterCoordinate();
}
