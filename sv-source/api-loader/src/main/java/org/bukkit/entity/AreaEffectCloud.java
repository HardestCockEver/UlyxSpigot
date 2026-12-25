package org.bukkit.entity;

import java.util.List;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface AreaEffectCloud extends Entity {
    int getDuration();

    void setDuration(int var1);

    int getWaitTime();

    void setWaitTime(int var1);

    int getReapplicationDelay();

    void setReapplicationDelay(int var1);

    int getDurationOnUse();

    void setDurationOnUse(int var1);

    float getRadius();

    void setRadius(float var1);

    float getRadiusOnUse();

    void setRadiusOnUse(float var1);

    float getRadiusPerTick();

    void setRadiusPerTick(float var1);

    @NotNull
    Particle getParticle();

    void setParticle(@NotNull Particle var1);

    <T> void setParticle(@NotNull Particle var1, @Nullable T var2);

    @Deprecated(since = "1.20.6", forRemoval = true)
    void setBasePotionData(@Nullable PotionData var1);

    @Deprecated(since = "1.20.6", forRemoval = true)
    @Nullable
    PotionData getBasePotionData();

    void setBasePotionType(@Nullable PotionType var1);

    @Nullable
    PotionType getBasePotionType();

    boolean hasCustomEffects();

    @NotNull
    List<PotionEffect> getCustomEffects();

    boolean addCustomEffect(@NotNull PotionEffect var1, boolean var2);

    boolean removeCustomEffect(@NotNull PotionEffectType var1);

    boolean hasCustomEffect(@NotNull PotionEffectType var1);

    void clearCustomEffects();

    @NotNull
    Color getColor();

    void setColor(@Nullable Color var1);

    @Nullable
    ProjectileSource getSource();

    void setSource(@Nullable ProjectileSource var1);

    @Nullable
    UUID getOwnerUniqueId();

    void setOwnerUniqueId(@Nullable UUID var1);
}
