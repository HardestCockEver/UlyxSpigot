package org.bukkit.entity;

import org.bukkit.damage.DamageSource;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Damageable extends Entity {
    void damage(double var1);

    void damage(double var1, @Nullable Entity var3);

    void damage(double var1, @NotNull DamageSource var3);

    double getHealth();

    void setHealth(double var1);

    default void heal(double amount) {
        this.heal(amount, EntityRegainHealthEvent.RegainReason.CUSTOM);
    }

    void heal(double var1, @NotNull EntityRegainHealthEvent.RegainReason var3);

    double getAbsorptionAmount();

    void setAbsorptionAmount(double var1);

    @Deprecated(since = "1.11")
    double getMaxHealth();

    @Deprecated(since = "1.11")
    void setMaxHealth(double var1);

    @Deprecated(since = "1.11")
    void resetMaxHealth();
}
