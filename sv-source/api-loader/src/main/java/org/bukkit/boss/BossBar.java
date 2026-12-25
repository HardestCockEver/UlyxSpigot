package org.bukkit.boss;

import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BossBar {
    @NotNull
    String getTitle();

    void setTitle(@Nullable String var1);

    @NotNull
    BarColor getColor();

    void setColor(@NotNull BarColor var1);

    @NotNull
    BarStyle getStyle();

    void setStyle(@NotNull BarStyle var1);

    void removeFlag(@NotNull BarFlag var1);

    void addFlag(@NotNull BarFlag var1);

    boolean hasFlag(@NotNull BarFlag var1);

    void setProgress(double var1);

    double getProgress();

    void addPlayer(@NotNull Player var1);

    void removePlayer(@NotNull Player var1);

    void removeAll();

    @NotNull
    List<Player> getPlayers();

    void setVisible(boolean var1);

    boolean isVisible();

    @Deprecated(since = "1.9")
    void show();

    @Deprecated(since = "1.9")
    void hide();
}
