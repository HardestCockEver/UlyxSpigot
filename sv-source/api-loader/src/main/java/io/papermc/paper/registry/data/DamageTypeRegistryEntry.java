package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import org.bukkit.damage.DamageEffect;
import org.bukkit.damage.DamageScaling;
import org.bukkit.damage.DamageType;
import org.bukkit.damage.DeathMessageType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface DamageTypeRegistryEntry {
    String messageId();

    DamageScaling damageScaling();

    float exhaustion();

    DamageEffect damageEffect();

    DeathMessageType deathMessageType();

    @Experimental
    @NonExtendable
    public interface Builder extends DamageTypeRegistryEntry, RegistryBuilder<DamageType> {
        @Contract(value = "_ -> this", mutates = "this")
        DamageTypeRegistryEntry.Builder messageId(String var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageTypeRegistryEntry.Builder exhaustion(float var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageTypeRegistryEntry.Builder damageScaling(DamageScaling var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageTypeRegistryEntry.Builder damageEffect(DamageEffect var1);

        @Contract(value = "_ -> this", mutates = "this")
        DamageTypeRegistryEntry.Builder deathMessageType(DeathMessageType var1);
    }
}
