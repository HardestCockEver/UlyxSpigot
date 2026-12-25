package org.bukkit;

import java.util.Date;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BanEntry<T> {
    @Deprecated(since = "1.20.1")
    @NotNull
    String getTarget();

    @NotNull
    T getBanTarget();

    @NotNull
    Date getCreated();

    void setCreated(@NotNull Date var1);

    @NotNull
    String getSource();

    void setSource(@NotNull String var1);

    @Nullable
    Date getExpiration();

    void setExpiration(@Nullable Date var1);

    @Nullable
    String getReason();

    void setReason(@Nullable String var1);

    void save();

    void remove();
}
