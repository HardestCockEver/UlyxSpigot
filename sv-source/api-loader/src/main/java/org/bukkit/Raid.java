package org.bukkit;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Raider;
import org.bukkit.persistence.PersistentDataHolder;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Raid extends PersistentDataHolder {
    boolean isStarted();

    long getActiveTicks();

    int getBadOmenLevel();

    void setBadOmenLevel(int var1);

    Location getLocation();

    Raid.RaidStatus getStatus();

    int getSpawnedGroups();

    int getTotalGroups();

    int getTotalWaves();

    void setTotalWaves(int var1);

    float getTotalHealth();

    Set<UUID> getHeroes();

    List<Raider> getRaiders();

    @Deprecated(forRemoval = true, since = "1.21.5")
    int getId();

    BossBar getBossBar();

    public static enum RaidStatus {
        ONGOING,
        VICTORY,
        LOSS,
        STOPPED;
    }
}
