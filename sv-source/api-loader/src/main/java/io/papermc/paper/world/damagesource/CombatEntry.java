package io.papermc.paper.world.damagesource;

import io.papermc.paper.InternalAPIBridge;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface CombatEntry {
    DamageSource getDamageSource();

    float getDamage();

    @Nullable FallLocationType getFallLocationType();

    float getFallDistance();

    static CombatEntry combatEntry(LivingEntity entity, DamageSource damageSource, float damage) {
        return InternalAPIBridge.get().createCombatEntry(entity, damageSource, damage);
    }

    static CombatEntry combatEntry(DamageSource damageSource, float damage, @Nullable FallLocationType fallLocationType, float fallDistance) {
        return InternalAPIBridge.get().createCombatEntry(damageSource, damage, fallLocationType, fallDistance);
    }
}
