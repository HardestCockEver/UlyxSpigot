package org.bukkit.scoreboard;

import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Scoreboard {
    @Deprecated(since = "1.13")
    @NotNull
    default Objective registerNewObjective(@NotNull String name, @NotNull String criteria) {
        return this.registerNewObjective(name, criteria, name);
    }

    @Deprecated
    @NotNull
    default Objective registerNewObjective(@NotNull String name, @NotNull String criteria, @Nullable Component displayName) {
        return this.registerNewObjective(name, criteria, displayName, RenderType.INTEGER);
    }

    @Deprecated
    @NotNull
    Objective registerNewObjective(@NotNull String var1, @NotNull String var2, @Nullable Component var3, @NotNull RenderType var4) throws IllegalArgumentException;

    @NotNull
    default Objective registerNewObjective(@NotNull String name, @NotNull Criteria criteria, @Nullable Component displayName) throws IllegalArgumentException {
        return this.registerNewObjective(name, criteria, displayName, RenderType.INTEGER);
    }

    @NotNull
    Objective registerNewObjective(@NotNull String var1, @NotNull Criteria var2, @Nullable Component var3, @NotNull RenderType var4) throws IllegalArgumentException;

    @Deprecated(since = "1.20.5")
    @NotNull
    default Objective registerNewObjective(@NotNull String name, @NotNull String criteria, @NotNull String displayName) {
        return this.registerNewObjective(name, criteria, displayName, RenderType.INTEGER);
    }

    @Deprecated(since = "1.20.5")
    @NotNull
    Objective registerNewObjective(@NotNull String var1, @NotNull String var2, @NotNull String var3, @NotNull RenderType var4);

    @Deprecated
    @NotNull
    default Objective registerNewObjective(@NotNull String name, @NotNull Criteria criteria, @NotNull String displayName) {
        return this.registerNewObjective(name, criteria, displayName, RenderType.INTEGER);
    }

    @Deprecated
    @NotNull
    default Objective registerNewObjective(@NotNull String name, @NotNull Criteria criteria, @NotNull String displayName, @NotNull RenderType renderType) {
        return this.registerNewObjective(name, criteria, LegacyComponentSerializer.legacySection().deserialize(displayName), renderType);
    }

    @Nullable
    Objective getObjective(@NotNull String var1);

    @Deprecated(since = "1.19.2")
    @NotNull
    Set<Objective> getObjectivesByCriteria(@NotNull String var1);

    @NotNull
    Set<Objective> getObjectivesByCriteria(@NotNull Criteria var1);

    @NotNull
    Set<Objective> getObjectives();

    @Nullable
    Objective getObjective(@NotNull DisplaySlot var1);

    @NotNull
    Set<Score> getScores(@NotNull OfflinePlayer var1);

    @NotNull
    Set<Score> getScores(@NotNull String var1);

    void resetScores(@NotNull OfflinePlayer var1);

    void resetScores(@NotNull String var1);

    @Nullable
    Team getPlayerTeam(@NotNull OfflinePlayer var1);

    @Nullable
    Team getEntryTeam(@NotNull String var1);

    @Nullable
    Team getTeam(@NotNull String var1);

    @NotNull
    Set<Team> getTeams();

    @NotNull
    Team registerNewTeam(@NotNull String var1);

    @Deprecated(since = "1.7.8")
    @NotNull
    Set<OfflinePlayer> getPlayers();

    @NotNull
    Set<String> getEntries();

    void clearSlot(@NotNull DisplaySlot var1);

    @NotNull
    Set<Score> getScoresFor(@NotNull Entity var1) throws IllegalArgumentException;

    void resetScoresFor(@NotNull Entity var1) throws IllegalArgumentException;

    @Nullable
    Team getEntityTeam(@NotNull Entity var1) throws IllegalArgumentException;
}
