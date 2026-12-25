package org.bukkit.entity;

import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

public interface FishHook extends Projectile {
    int getMinWaitTime();

    void setMinWaitTime(int var1);

    int getMaxWaitTime();

    void setMaxWaitTime(int var1);

    void setWaitTime(int var1, int var2);

    int getMinLureTime();

    void setMinLureTime(int var1);

    int getMaxLureTime();

    void setMaxLureTime(int var1);

    void setLureTime(int var1, int var2);

    float getMinLureAngle();

    void setMinLureAngle(float var1);

    float getMaxLureAngle();

    void setMaxLureAngle(float var1);

    void setLureAngle(float var1, float var2);

    boolean getApplyLure();

    void setApplyLure(boolean var1);

    @Deprecated(since = "1.9.2", forRemoval = true)
    double getBiteChance();

    @Deprecated(since = "1.9.2", forRemoval = true)
    void setBiteChance(double var1) throws IllegalArgumentException;

    boolean isInOpenWater();

    @Nullable
    Entity getHookedEntity();

    void setHookedEntity(@Nullable Entity var1);

    boolean pullHookedEntity();

    boolean isSkyInfluenced();

    void setSkyInfluenced(boolean var1);

    boolean isRainInfluenced();

    void setRainInfluenced(boolean var1);

    @NotNull
    FishHook.HookState getState();

    int getWaitTime();

    void setWaitTime(int var1);

    @Range(from = 0L, to = 2147483647L) int getTimeUntilBite();

    void setTimeUntilBite(@Range(from = 1L, to = 2147483647L) int var1) throws IllegalArgumentException;

    void resetFishingState();

    int retrieve(@NotNull EquipmentSlot var1);

    public static enum HookState {
        UNHOOKED,
        HOOKED_ENTITY,
        BOBBING;
    }
}
