package org.bukkit;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.persistence.PersistentDataContainerView;
import io.papermc.paper.persistence.PersistentDataViewHolder;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import net.kyori.adventure.text.object.PlayerHeadObjectContents.Builder;
import net.kyori.adventure.text.object.PlayerHeadObjectContents.SkinSource;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.entity.AnimalTamer;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.permissions.ServerOperator;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface OfflinePlayer extends ServerOperator, AnimalTamer, ConfigurationSerializable, PersistentDataViewHolder, SkinSource {
    boolean isOnline();

    boolean isConnected();

    @Override
    @Nullable String getName();

    @Override
    UUID getUniqueId();

    PlayerProfile getPlayerProfile();

    boolean isBanned();

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(@Nullable String reason) {
        return this.banPlayer(reason, null, null);
    }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(@Nullable String reason, @Nullable String source) {
        return this.banPlayer(reason, null, source);
    }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(@Nullable String reason, @Nullable Date expires) {
        return this.banPlayer(reason, expires, null);
    }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(@Nullable String reason, @Nullable Date expires, @Nullable String source) {
        return this.banPlayer(reason, expires, source, true);
    }

    @Deprecated(since = "1.20.4")
    default BanEntry banPlayer(@Nullable String reason, @Nullable Date expires, @Nullable String source, boolean kickIfOnline) {
        BanEntry banEntry = Bukkit.getServer().getBanList(BanList.Type.NAME).addBan(this.getName(), reason, expires, source);
        if (kickIfOnline && this.isOnline()) {
            this.getPlayer().kickPlayer(reason);
        }

        return banEntry;
    }

    <E extends BanEntry<? super PlayerProfile>> @Nullable E ban(@Nullable String var1, @Nullable Date var2, @Nullable String var3);

    <E extends BanEntry<? super PlayerProfile>> @Nullable E ban(@Nullable String var1, @Nullable Instant var2, @Nullable String var3);

    <E extends BanEntry<? super PlayerProfile>> @Nullable E ban(@Nullable String var1, @Nullable Duration var2, @Nullable String var3);

    boolean isWhitelisted();

    void setWhitelisted(boolean var1);

    @Nullable Player getPlayer();

    long getFirstPlayed();

    @Deprecated
    long getLastPlayed();

    boolean hasPlayedBefore();

    @Deprecated(since = "1.20.4")
    default @Nullable Location getBedSpawnLocation() {
        return this.getRespawnLocation();
    }

    long getLastLogin();

    long getLastSeen();

    default @Nullable Location getRespawnLocation() {
        return this.getRespawnLocation(false);
    }

    @Nullable Location getRespawnLocation(boolean var1);

    void incrementStatistic(Statistic var1) throws IllegalArgumentException;

    void decrementStatistic(Statistic var1) throws IllegalArgumentException;

    void incrementStatistic(Statistic var1, int var2) throws IllegalArgumentException;

    void decrementStatistic(Statistic var1, int var2) throws IllegalArgumentException;

    void setStatistic(Statistic var1, int var2) throws IllegalArgumentException;

    int getStatistic(Statistic var1) throws IllegalArgumentException;

    void incrementStatistic(Statistic var1, Material var2) throws IllegalArgumentException;

    void decrementStatistic(Statistic var1, Material var2) throws IllegalArgumentException;

    int getStatistic(Statistic var1, Material var2) throws IllegalArgumentException;

    void incrementStatistic(Statistic var1, Material var2, int var3) throws IllegalArgumentException;

    void decrementStatistic(Statistic var1, Material var2, int var3) throws IllegalArgumentException;

    void setStatistic(Statistic var1, Material var2, int var3) throws IllegalArgumentException;

    void incrementStatistic(Statistic var1, EntityType var2) throws IllegalArgumentException;

    void decrementStatistic(Statistic var1, EntityType var2) throws IllegalArgumentException;

    int getStatistic(Statistic var1, EntityType var2) throws IllegalArgumentException;

    void incrementStatistic(Statistic var1, EntityType var2, int var3) throws IllegalArgumentException;

    void decrementStatistic(Statistic var1, EntityType var2, int var3);

    void setStatistic(Statistic var1, EntityType var2, int var3);

    @Nullable Location getLastDeathLocation();

    @Nullable Location getLocation();

    @Override
    PersistentDataContainerView getPersistentDataContainer();

    default void applySkinToPlayerHeadContents(Builder builder) {
        builder.skin(this.getPlayerProfile());
    }
}
