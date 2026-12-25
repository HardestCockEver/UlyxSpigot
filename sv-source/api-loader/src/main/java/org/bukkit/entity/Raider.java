package org.bukkit.entity;

import org.bukkit.Raid;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Raider extends Monster {
    void setRaid(@Nullable Raid var1);

    @Nullable
    Raid getRaid();

    int getWave();

    void setWave(int var1);

    @Nullable
    Block getPatrolTarget();

    void setPatrolTarget(@Nullable Block var1);

    boolean isPatrolLeader();

    void setPatrolLeader(boolean var1);

    boolean isCanJoinRaid();

    void setCanJoinRaid(boolean var1);

    int getTicksOutsideRaid();

    void setTicksOutsideRaid(int var1);

    boolean isCelebrating();

    void setCelebrating(boolean var1);

    @NotNull
    Sound getCelebrationSound();
}
