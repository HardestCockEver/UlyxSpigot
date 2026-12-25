package org.bukkit.entity;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

public interface Zombie extends Monster, Ageable {
    @Deprecated(since = "1.16.2")
    boolean isBaby();

    @Deprecated(since = "1.16.2")
    void setBaby(boolean var1);

    @Deprecated(since = "1.10.2", forRemoval = true)
    boolean isVillager();

    @Deprecated(since = "1.9", forRemoval = true)
    @Contract("_ -> fail")
    void setVillager(boolean var1);

    @Deprecated(since = "1.10.2", forRemoval = true)
    @Contract("_ -> fail")
    void setVillagerProfession(Villager.Profession var1);

    @Deprecated(since = "1.10.2", forRemoval = true)
    @Nullable
    @Contract("-> null")
    Villager.Profession getVillagerProfession();

    boolean isConverting();

    int getConversionTime();

    void setConversionTime(int var1);

    boolean canBreakDoors();

    void setCanBreakDoors(boolean var1);

    boolean isDrowning();

    @Deprecated
    void startDrowning(int var1);

    void stopDrowning();

    @Deprecated
    void setArmsRaised(boolean var1);

    @Deprecated
    boolean isArmsRaised();

    boolean shouldBurnInDay();

    void setShouldBurnInDay(boolean var1);

    @Deprecated(since = "1.21.2", forRemoval = true)
    boolean supportsBreakingDoors();
}
