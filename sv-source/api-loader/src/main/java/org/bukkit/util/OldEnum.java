package org.bukkit.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

@Deprecated(since = "1.21", forRemoval = true)
@Internal
@ScheduledForRemoval(inVersion = "1.22")
public interface OldEnum<T extends OldEnum<T>> extends Comparable<T> {
    @Deprecated(since = "1.21", forRemoval = true)
    @ScheduledForRemoval(inVersion = "1.22")
    int compareTo(@NotNull T var1);

    @Deprecated(since = "1.21", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    String name();

    @Deprecated(since = "1.21", forRemoval = true)
    @ScheduledForRemoval(inVersion = "1.22")
    int ordinal();
}
