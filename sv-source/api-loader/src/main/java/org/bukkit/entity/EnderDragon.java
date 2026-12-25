package org.bukkit.entity;

import org.bukkit.Location;
import org.bukkit.boss.DragonBattle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface EnderDragon extends ComplexLivingEntity, Boss, Mob, Enemy {
    @NotNull
    EnderDragon.Phase getPhase();

    void setPhase(@NotNull EnderDragon.Phase var1);

    @Nullable
    DragonBattle getDragonBattle();

    int getDeathAnimationTicks();

    @NotNull
    Location getPodium();

    void setPodium(@Nullable Location var1);

    public static enum Phase {
        CIRCLING,
        STRAFING,
        FLY_TO_PORTAL,
        LAND_ON_PORTAL,
        LEAVE_PORTAL,
        BREATH_ATTACK,
        SEARCH_FOR_BREATH_ATTACK_TARGET,
        ROAR_BEFORE_ATTACK,
        CHARGE_PLAYER,
        DYING,
        HOVER;
    }
}
