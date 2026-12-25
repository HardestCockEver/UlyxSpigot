package org.bukkit.entity;

import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Firework extends Projectile {
    @NotNull
    FireworkMeta getFireworkMeta();

    void setFireworkMeta(@NotNull FireworkMeta var1);

    boolean setAttachedTo(@Nullable LivingEntity var1);

    @Nullable
    LivingEntity getAttachedTo();

    @Deprecated(forRemoval = true)
    boolean setLife(int var1);

    @Deprecated(forRemoval = true)
    int getLife();

    @Deprecated(forRemoval = true)
    boolean setMaxLife(int var1);

    @Deprecated(forRemoval = true)
    int getMaxLife();

    void detonate();

    boolean isDetonated();

    boolean isShotAtAngle();

    void setShotAtAngle(boolean var1);

    @Nullable
    UUID getSpawningEntity();

    @Deprecated
    @Nullable
    default LivingEntity getBoostedEntity() {
        return this.getAttachedTo();
    }

    @NotNull
    ItemStack getItem();

    void setItem(@Nullable ItemStack var1);

    int getTicksFlown();

    void setTicksFlown(int var1);

    int getTicksToDetonate();

    void setTicksToDetonate(int var1);
}
