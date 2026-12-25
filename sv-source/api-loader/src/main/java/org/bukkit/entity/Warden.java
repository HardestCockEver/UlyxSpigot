package org.bukkit.entity;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Warden extends Monster {
    int getAnger();

    int getAnger(@NotNull Entity var1);

    int getHighestAnger();

    void increaseAnger(@NotNull Entity var1, int var2);

    void setAnger(@NotNull Entity var1, int var2);

    void clearAnger(@NotNull Entity var1);

    @Nullable
    LivingEntity getEntityAngryAt();

    void setDisturbanceLocation(@NotNull Location var1);

    @NotNull
    Warden.AngerLevel getAngerLevel();

    public static enum AngerLevel {
        CALM,
        AGITATED,
        ANGRY;
    }
}
