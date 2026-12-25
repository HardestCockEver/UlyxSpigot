package org.bukkit;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BanList<T> {
    @Deprecated(since = "1.20.1")
    @Nullable
    <E extends BanEntry<? super T>> E getBanEntry(@NotNull String var1);

    @Nullable
    BanEntry<T> getBanEntry(@NotNull T var1);

    @Deprecated(since = "1.20.1")
    @Nullable
    <E extends BanEntry<? super T>> E addBan(@NotNull String var1, @Nullable String var2, @Nullable Date var3, @Nullable String var4);

    @Nullable
    BanEntry<T> addBan(@NotNull T var1, @Nullable String var2, @Nullable Date var3, @Nullable String var4);

    @Nullable
    BanEntry<T> addBan(@NotNull T var1, @Nullable String var2, @Nullable Instant var3, @Nullable String var4);

    @Nullable
    BanEntry<T> addBan(@NotNull T var1, @Nullable String var2, @Nullable Duration var3, @Nullable String var4);

    @Deprecated(since = "1.20.1")
    @NotNull
    Set<BanEntry> getBanEntries();

    @NotNull
    <E extends BanEntry<? super T>> Set<E> getEntries();

    boolean isBanned(@NotNull T var1);

    @Deprecated(since = "1.20.1")
    boolean isBanned(@NotNull String var1);

    void pardon(@NotNull T var1);

    @Deprecated(since = "1.20.1")
    void pardon(@NotNull String var1);

    @Deprecated(since = "1.20.4")
    public static enum Type {
        @Deprecated(since = "1.20.1")
        NAME,
        IP,
        PROFILE;
    }
}
