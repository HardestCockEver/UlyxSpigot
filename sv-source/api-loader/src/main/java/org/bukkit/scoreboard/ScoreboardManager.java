package org.bukkit.scoreboard;

import org.jetbrains.annotations.NotNull;

public interface ScoreboardManager {
    @NotNull
    Scoreboard getMainScoreboard();

    @NotNull
    Scoreboard getNewScoreboard();
}
