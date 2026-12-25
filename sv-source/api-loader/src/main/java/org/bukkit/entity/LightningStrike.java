package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface LightningStrike extends Entity {
    boolean isEffect();

    @Deprecated
    int getFlashes();

    @Deprecated
    void setFlashes(int var1);

    int getLifeTicks();

    void setLifeTicks(int var1);

    @Nullable
    Player getCausingPlayer();

    void setCausingPlayer(@Nullable Player var1);

    @Deprecated(forRemoval = true)
    @NotNull
    LightningStrike.Spigot spigot();

    int getFlashCount();

    void setFlashCount(int var1);

    @Nullable
    Entity getCausingEntity();

    @Deprecated(forRemoval = true)
    public static class Spigot extends Entity.Spigot {
        @Deprecated(since = "1.20.4", forRemoval = true)
        public boolean isSilent() {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
