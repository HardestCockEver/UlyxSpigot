package org.bukkit.event.entity;

import com.google.common.base.Function;
import java.util.Map;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityDamageByBlockEvent extends EntityDamageEvent {
    private final Block damager;
    private final BlockState damagerState;

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    public EntityDamageByBlockEvent(@Nullable Block damager, @NotNull Entity damagee, @NotNull EntityDamageEvent.DamageCause cause, double damage) {
        this(damager, damager != null ? damager.getState() : null, damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), damage);
    }

    @Internal
    public EntityDamageByBlockEvent(
        @Nullable Block damager,
        @Nullable BlockState damagerState,
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull DamageSource damageSource,
        double damage
    ) {
        super(damagee, cause, damageSource, damage);
        this.damager = damager;
        this.damagerState = damagerState;
    }

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    public EntityDamageByBlockEvent(
        @Nullable Block damager,
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions
    ) {
        this(
            damager,
            damager != null ? damager.getState() : null,
            damagee,
            cause,
            damager != null
                ? DamageSource.builder(DamageType.GENERIC).withDamageLocation(damager.getLocation()).build()
                : DamageSource.builder(DamageType.GENERIC).build(),
            modifiers,
            modifierFunctions
        );
    }

    @Internal
    public EntityDamageByBlockEvent(
        @Nullable Block damager,
        @Nullable BlockState damagerState,
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull DamageSource damageSource,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions
    ) {
        super(damagee, cause, damageSource, modifiers, modifierFunctions);
        this.damager = damager;
        this.damagerState = damagerState;
    }

    @Nullable
    public Block getDamager() {
        return this.damager;
    }

    @Nullable
    public BlockState getDamagerBlockState() {
        return this.damagerState;
    }
}
