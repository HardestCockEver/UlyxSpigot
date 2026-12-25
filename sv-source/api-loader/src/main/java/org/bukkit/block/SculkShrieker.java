package org.bukkit.block;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

public interface SculkShrieker extends TileState {
    int getWarningLevel();

    void setWarningLevel(int var1);

    void tryShriek(@Nullable Player var1);
}
