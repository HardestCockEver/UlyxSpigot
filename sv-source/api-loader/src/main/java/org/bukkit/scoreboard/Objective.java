package org.bukkit.scoreboard;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Objective {
    @NotNull
    String getName();

    @NotNull Component displayName();

    void displayName(@Nullable Component var1);

    @Deprecated
    @NotNull
    String getDisplayName();

    @Deprecated
    void setDisplayName(@NotNull String var1);

    @Deprecated(since = "1.19.2")
    @NotNull
    String getCriteria();

    @NotNull
    Criteria getTrackedCriteria();

    boolean isModifiable();

    @Nullable
    Scoreboard getScoreboard();

    void unregister();

    void setDisplaySlot(@Nullable DisplaySlot var1);

    @Nullable
    DisplaySlot getDisplaySlot();

    void setRenderType(@NotNull RenderType var1);

    @NotNull
    RenderType getRenderType();

    @NotNull
    Score getScore(@NotNull OfflinePlayer var1);

    @NotNull
    Score getScore(@NotNull String var1);

    @NotNull
    Score getScoreFor(@NotNull Entity var1) throws IllegalArgumentException, IllegalStateException;

    boolean willAutoUpdateDisplay();

    void setAutoUpdateDisplay(boolean var1);

    @Nullable
    NumberFormat numberFormat();

    void numberFormat(@Nullable NumberFormat var1);
}
