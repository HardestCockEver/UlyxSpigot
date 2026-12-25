package org.bukkit.scoreboard;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.audience.ForwardingAudience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Team extends ForwardingAudience {
    @NotNull
    String getName();

    @NotNull Component displayName();

    void displayName(@Nullable Component var1);

    @NotNull Component prefix();

    void prefix(@Nullable Component var1);

    @NotNull Component suffix();

    void suffix(@Nullable Component var1);

    boolean hasColor();

    @NotNull TextColor color();

    void color(@Nullable NamedTextColor var1);

    @Deprecated
    @NotNull
    String getDisplayName();

    @Deprecated
    void setDisplayName(@NotNull String var1);

    @Deprecated
    @NotNull
    String getPrefix();

    @Deprecated
    void setPrefix(@NotNull String var1);

    @Deprecated
    @NotNull
    String getSuffix();

    @Deprecated
    void setSuffix(@NotNull String var1);

    @Deprecated
    @NotNull
    ChatColor getColor();

    @Deprecated
    void setColor(@NotNull ChatColor var1);

    boolean allowFriendlyFire();

    void setAllowFriendlyFire(boolean var1);

    boolean canSeeFriendlyInvisibles();

    void setCanSeeFriendlyInvisibles(boolean var1);

    @Deprecated(since = "1.9")
    @NotNull
    NameTagVisibility getNameTagVisibility();

    @Deprecated(since = "1.9")
    void setNameTagVisibility(@NotNull NameTagVisibility var1);

    @Deprecated(since = "1.8.6")
    @NotNull
    Set<OfflinePlayer> getPlayers();

    @NotNull
    Set<String> getEntries();

    int getSize();

    @Nullable
    Scoreboard getScoreboard();

    void addPlayer(@NotNull OfflinePlayer var1);

    void addEntry(@NotNull String var1);

    default void addEntities(@NotNull Entity... entities) {
        this.addEntities(List.of(entities));
    }

    void addEntities(@NotNull Collection<Entity> var1) throws IllegalStateException, IllegalArgumentException;

    default void addEntries(@NotNull String... entries) throws IllegalStateException, IllegalArgumentException {
        this.addEntries(List.of(entries));
    }

    void addEntries(@NotNull Collection<String> var1) throws IllegalStateException, IllegalArgumentException;

    boolean removePlayer(@NotNull OfflinePlayer var1);

    boolean removeEntry(@NotNull String var1);

    default boolean removeEntities(@NotNull Entity... entities) throws IllegalStateException, IllegalArgumentException {
        return this.removeEntities(List.of(entities));
    }

    boolean removeEntities(@NotNull Collection<Entity> var1) throws IllegalStateException, IllegalArgumentException;

    default boolean removeEntries(@NotNull String... entries) throws IllegalStateException, IllegalArgumentException {
        return this.removeEntries(List.of(entries));
    }

    boolean removeEntries(@NotNull Collection<String> var1) throws IllegalStateException, IllegalArgumentException;

    void unregister();

    boolean hasPlayer(@NotNull OfflinePlayer var1);

    boolean hasEntry(@NotNull String var1);

    @NotNull
    Team.OptionStatus getOption(@NotNull Team.Option var1);

    void setOption(@NotNull Team.Option var1, @NotNull Team.OptionStatus var2);

    void addEntity(@NotNull Entity var1) throws IllegalStateException, IllegalArgumentException;

    boolean removeEntity(@NotNull Entity var1) throws IllegalStateException, IllegalArgumentException;

    boolean hasEntity(@NotNull Entity var1) throws IllegalStateException, IllegalArgumentException;

    public static enum Option {
        NAME_TAG_VISIBILITY,
        DEATH_MESSAGE_VISIBILITY,
        COLLISION_RULE;
    }

    public static enum OptionStatus {
        ALWAYS,
        NEVER,
        FOR_OTHER_TEAMS,
        FOR_OWN_TEAM;
    }
}
