package org.bukkit.entity;

import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ZombieVillager extends Zombie {
    @Override
    void setVillagerProfession(@NotNull Villager.Profession var1);

    @NotNull
    @Override
    Villager.Profession getVillagerProfession();

    @NotNull
    Villager.Type getVillagerType();

    void setVillagerType(@NotNull Villager.Type var1);

    @Override
    boolean isConverting();

    @Override
    int getConversionTime();

    @Override
    void setConversionTime(int var1);

    @Nullable
    OfflinePlayer getConversionPlayer();

    void setConversionPlayer(@Nullable OfflinePlayer var1);

    void setConversionTime(int var1, boolean var2);
}
