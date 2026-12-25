package org.bukkit.entity;

import java.util.List;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

public interface AbstractArrow extends Projectile {
    @Deprecated(since = "1.21", forRemoval = true)
    int getKnockbackStrength();

    @Deprecated(since = "1.21", forRemoval = true)
    void setKnockbackStrength(int var1);

    double getDamage();

    void setDamage(double var1);

    int getPierceLevel();

    void setPierceLevel(int var1);

    boolean isCritical();

    void setCritical(boolean var1);

    boolean isInBlock();

    @Deprecated(since = "1.21.4")
    @Nullable
    Block getAttachedBlock();

    @NotNull
    @Unmodifiable List<Block> getAttachedBlocks();

    @NotNull
    AbstractArrow.PickupStatus getPickupStatus();

    void setPickupStatus(@NotNull AbstractArrow.PickupStatus var1);

    boolean isShotFromCrossbow();

    @Deprecated(since = "1.21", forRemoval = true)
    void setShotFromCrossbow(boolean var1);

    @Deprecated(forRemoval = true, since = "1.20.4")
    @NotNull
    ItemStack getItem();

    @Deprecated(forRemoval = true, since = "1.20.4")
    void setItem(@NotNull ItemStack var1);

    @Nullable
    ItemStack getWeapon();

    void setWeapon(@NotNull ItemStack var1);

    @Deprecated
    default AbstractArrow.PickupRule getPickupRule() {
        return AbstractArrow.PickupRule.valueOf(this.getPickupStatus().name());
    }

    @Deprecated
    default void setPickupRule(AbstractArrow.PickupRule rule) {
        this.setPickupStatus(AbstractArrow.PickupStatus.valueOf(rule.name()));
    }

    @NotNull
    ItemStack getItemStack();

    void setItemStack(@NotNull ItemStack var1);

    void setLifetimeTicks(int var1);

    int getLifetimeTicks();

    @NotNull
    Sound getHitSound();

    void setHitSound(@NotNull Sound var1);

    void setShooter(@Nullable ProjectileSource var1, boolean var2);

    @Deprecated
    public static enum PickupRule {
        DISALLOWED,
        ALLOWED,
        CREATIVE_ONLY;
    }

    public static enum PickupStatus {
        DISALLOWED,
        ALLOWED,
        CREATIVE_ONLY;
    }
}
