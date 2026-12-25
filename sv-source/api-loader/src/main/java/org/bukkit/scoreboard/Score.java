package org.bukkit.scoreboard;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Score {
    @Deprecated(since = "1.7.8")
    @NotNull
    OfflinePlayer getPlayer();

    @NotNull
    String getEntry();

    @NotNull
    Objective getObjective();

    int getScore();

    void setScore(int var1);

    boolean isScoreSet();

    @Nullable
    Scoreboard getScoreboard();

    void resetScore() throws IllegalStateException;

    boolean isTriggerable();

    void setTriggerable(boolean var1);

    @Nullable
    Component customName();

    void customName(@Nullable Component var1);

    @Nullable
    NumberFormat numberFormat();

    void numberFormat(@Nullable NumberFormat var1);
}
