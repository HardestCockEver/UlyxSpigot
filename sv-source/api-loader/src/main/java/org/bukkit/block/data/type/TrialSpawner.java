package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.NotNull;

public interface TrialSpawner extends BlockData {
    @NotNull
    TrialSpawner.State getTrialSpawnerState();

    void setTrialSpawnerState(@NotNull TrialSpawner.State var1);

    boolean isOminous();

    void setOminous(boolean var1);

    public static enum State {
        INACTIVE,
        WAITING_FOR_PLAYERS,
        ACTIVE,
        WAITING_FOR_REWARD_EJECTION,
        EJECTING_REWARD,
        COOLDOWN;
    }
}
