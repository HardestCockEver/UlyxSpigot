package org.bukkit.event.entity;

import com.google.common.base.Function;
import java.util.Map;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityDamageByEntityEvent extends EntityDamageEvent {
    private final Entity damager;
    private final boolean critical;

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    public EntityDamageByEntityEvent(@NotNull Entity damager, @NotNull Entity damagee, @NotNull EntityDamageEvent.DamageCause cause, double damage) {
        this(damager, damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), damage);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public EntityDamageByEntityEvent(
        @NotNull Entity damager, @NotNull Entity damagee, @NotNull EntityDamageEvent.DamageCause cause, @NotNull DamageSource damageSource, double damage
    ) {
        super(damagee, cause, damageSource, damage);
        this.damager = damager;
        this.critical = false;
    }

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    public EntityDamageByEntityEvent(
        @NotNull Entity damager,
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions
    ) {
        this(damager, damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), modifiers, modifierFunctions);
    }

    @Deprecated(forRemoval = true)
    @Internal
    public EntityDamageByEntityEvent(
        @NotNull Entity damager,
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull DamageSource damageSource,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions
    ) {
        super(damagee, cause, damageSource, modifiers, modifierFunctions);
        this.damager = damager;
        this.critical = false;
    }

    @Internal
    public EntityDamageByEntityEvent(
        @NotNull Entity damager,
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull DamageSource damageSource,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions,
        boolean critical
    ) {
        super(damagee, cause, damageSource, modifiers, modifierFunctions);
        this.damager = damager;
        this.critical = critical;
    }

    @NotNull
    public Entity getDamager() {
        return this.damager;
    }

    public boolean isCritical() {
        return this.critical;
    }

    @NotNull
    @Override
    public DamageSource getDamageSource() {
        return super.getDamageSource();
    }
}
