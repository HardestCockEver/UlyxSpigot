package org.bukkit.block;

import java.util.Collection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.spawner.TrialSpawnerConfiguration;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TrialSpawner extends TileState {
    long getCooldownEnd();

    void setCooldownEnd(long var1);

    long getNextSpawnAttempt();

    void setNextSpawnAttempt(long var1);

    int getCooldownLength();

    void setCooldownLength(int var1);

    int getRequiredPlayerRange();

    void setRequiredPlayerRange(int var1);

    Collection<Player> getTrackedPlayers();

    boolean isTrackingPlayer(Player var1);

    void startTrackingPlayer(Player var1);

    void stopTrackingPlayer(Player var1);

    Collection<Entity> getTrackedEntities();

    boolean isTrackingEntity(Entity var1);

    void startTrackingEntity(Entity var1);

    void stopTrackingEntity(Entity var1);

    boolean isOminous();

    void setOminous(boolean var1);

    @Experimental
    TrialSpawnerConfiguration getNormalConfiguration();

    @Experimental
    TrialSpawnerConfiguration getOminousConfiguration();
}
