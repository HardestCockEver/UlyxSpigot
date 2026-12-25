package org.bukkit.event.entity;

import com.google.common.base.Function;
import com.google.common.base.Functions;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class EntityDamageEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private static final EntityDamageEvent.DamageModifier[] MODIFIERS = EntityDamageEvent.DamageModifier.values();
    private static final Function<? super Double, Double> ZERO = Functions.constant(-0.0);
    private final Map<EntityDamageEvent.DamageModifier, Double> modifiers;
    private final Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions;
    private final Map<EntityDamageEvent.DamageModifier, Double> originals;
    private final EntityDamageEvent.DamageCause cause;
    private final DamageSource damageSource;
    private boolean cancelled;

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    public EntityDamageEvent(@NotNull Entity damagee, @NotNull EntityDamageEvent.DamageCause cause, double damage) {
        this(damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), damage);
    }

    @Internal
    public EntityDamageEvent(@NotNull Entity damagee, @NotNull EntityDamageEvent.DamageCause cause, @NotNull DamageSource damageSource, double damage) {
        this(
            damagee,
            cause,
            damageSource,
            new EnumMap<>(ImmutableMap.of(EntityDamageEvent.DamageModifier.BASE, damage)),
            new EnumMap<>(ImmutableMap.of(EntityDamageEvent.DamageModifier.BASE, ZERO))
        );
    }

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    public EntityDamageEvent(
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions
    ) {
        this(damagee, cause, DamageSource.builder(DamageType.GENERIC).build(), modifiers, modifierFunctions);
    }

    @Internal
    public EntityDamageEvent(
        @NotNull Entity damagee,
        @NotNull EntityDamageEvent.DamageCause cause,
        @NotNull DamageSource damageSource,
        @NotNull Map<EntityDamageEvent.DamageModifier, Double> modifiers,
        @NotNull Map<EntityDamageEvent.DamageModifier, ? extends Function<? super Double, Double>> modifierFunctions
    ) {
        super(damagee);
        Preconditions.checkArgument(modifiers.containsKey(EntityDamageEvent.DamageModifier.BASE), "BASE DamageModifier missing");
        Preconditions.checkArgument(!modifiers.containsKey(null), "Cannot have null DamageModifier");
        Preconditions.checkArgument(modifiers.values().stream().allMatch(Objects::nonNull), "Cannot have null modifier values");
        Preconditions.checkArgument(modifiers.keySet().equals(modifierFunctions.keySet()), "Must have a modifier function for each DamageModifier");
        Preconditions.checkArgument(modifierFunctions.values().stream().allMatch(Objects::nonNull), "Cannot have null modifier function");
        this.originals = new EnumMap<>(modifiers);
        this.cause = cause;
        this.modifiers = modifiers;
        this.modifierFunctions = modifierFunctions;
        this.damageSource = damageSource;
    }

    public double getOriginalDamage(@NotNull EntityDamageEvent.DamageModifier type) throws IllegalArgumentException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        Double damage = this.originals.get(type);
        return damage != null ? damage : 0.0;
    }

    public void setDamage(@NotNull EntityDamageEvent.DamageModifier type, double damage) throws IllegalArgumentException, UnsupportedOperationException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        if (!this.modifiers.containsKey(type)) {
            throw new UnsupportedOperationException(type + " is not applicable to " + this.getEntity());
        } else {
            this.modifiers.put(type, damage);
        }
    }

    public double getDamage(@NotNull EntityDamageEvent.DamageModifier type) throws IllegalArgumentException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        Double damage = this.modifiers.get(type);
        return damage == null ? 0.0 : damage;
    }

    public boolean isApplicable(@NotNull EntityDamageEvent.DamageModifier type) throws IllegalArgumentException {
        Preconditions.checkArgument(type != null, "Cannot have null DamageModifier");
        return this.modifiers.containsKey(type);
    }

    public double getDamage() {
        return this.getDamage(EntityDamageEvent.DamageModifier.BASE);
    }

    public final double getFinalDamage() {
        double damage = 0.0;

        for (EntityDamageEvent.DamageModifier modifier : MODIFIERS) {
            damage += this.getDamage(modifier);
        }

        return damage;
    }

    public void setDamage(double damage) {
        double remaining = damage;
        double oldRemaining = this.getDamage(EntityDamageEvent.DamageModifier.BASE);

        for (EntityDamageEvent.DamageModifier modifier : MODIFIERS) {
            if (this.isApplicable(modifier)) {
                Function<? super Double, Double> modifierFunction = (Function<? super Double, Double>)this.modifierFunctions.get(modifier);
                double newVanilla = (Double)modifierFunction.apply(remaining);
                double oldVanilla = (Double)modifierFunction.apply(oldRemaining);
                double difference = oldVanilla - newVanilla;
                double old = this.getDamage(modifier);
                if (old > 0.0) {
                    this.setDamage(modifier, Math.max(0.0, old - difference));
                } else {
                    this.setDamage(modifier, Math.min(0.0, old - difference));
                }

                remaining += newVanilla;
                oldRemaining += oldVanilla;
            }
        }

        this.setDamage(EntityDamageEvent.DamageModifier.BASE, damage);
    }

    @NotNull
    public EntityDamageEvent.DamageCause getCause() {
        return this.cause;
    }

    @NotNull
    public DamageSource getDamageSource() {
        return this.damageSource;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    public static enum DamageCause {
        KILL,
        WORLD_BORDER,
        CONTACT,
        ENTITY_ATTACK,
        ENTITY_SWEEP_ATTACK,
        PROJECTILE,
        SUFFOCATION,
        FALL,
        FIRE,
        FIRE_TICK,
        MELTING,
        LAVA,
        DROWNING,
        BLOCK_EXPLOSION,
        ENTITY_EXPLOSION,
        VOID,
        LIGHTNING,
        SUICIDE,
        STARVATION,
        POISON,
        MAGIC,
        WITHER,
        FALLING_BLOCK,
        THORNS,
        @Deprecated
        DRAGON_BREATH,
        FLY_INTO_WALL,
        HOT_FLOOR,
        CAMPFIRE,
        CRAMMING,
        DRYOUT,
        FREEZE,
        SONIC_BOOM,
        CUSTOM;
    }

    @Deprecated(since = "1.12")
    public static enum DamageModifier {
        BASE,
        INVULNERABILITY_REDUCTION,
        FREEZING,
        HARD_HAT,
        BLOCKING,
        ARMOR,
        RESISTANCE,
        MAGIC,
        ABSORPTION;
    }
}
