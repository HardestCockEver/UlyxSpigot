package org.bukkit.boss;

import io.papermc.paper.math.Position;
import java.util.Collection;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EnderDragon;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

public interface DragonBattle {
    @Nullable
    EnderDragon getEnderDragon();

    @NotNull
    BossBar getBossBar();

    @Nullable
    Location getEndPortalLocation();

    boolean generateEndPortal(boolean var1);

    boolean hasBeenPreviouslyKilled();

    void setPreviouslyKilled(boolean var1);

    void initiateRespawn();

    boolean initiateRespawn(@Nullable Collection<EnderCrystal> var1);

    @NotNull
    DragonBattle.RespawnPhase getRespawnPhase();

    boolean setRespawnPhase(@NotNull DragonBattle.RespawnPhase var1);

    void resetCrystals();

    int getGatewayCount();

    boolean spawnNewGateway();

    void spawnNewGateway(@NotNull Position var1);

    @NotNull @Unmodifiable List<EnderCrystal> getRespawnCrystals();

    @NotNull @Unmodifiable List<EnderCrystal> getHealingCrystals();

    public static enum RespawnPhase {
        START,
        PREPARING_TO_SUMMON_PILLARS,
        SUMMONING_PILLARS,
        SUMMONING_DRAGON,
        END,
        NONE;
    }
}
