package org.bukkit.attribute;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Translatable;
import org.bukkit.util.OldEnum;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.ScheduledForRemoval;

public interface Attribute extends OldEnum<Attribute>, Keyed, Translatable, net.kyori.adventure.translation.Translatable {
    Attribute MAX_HEALTH = getAttribute("max_health");
    Attribute FOLLOW_RANGE = getAttribute("follow_range");
    Attribute KNOCKBACK_RESISTANCE = getAttribute("knockback_resistance");
    Attribute MOVEMENT_SPEED = getAttribute("movement_speed");
    Attribute FLYING_SPEED = getAttribute("flying_speed");
    Attribute ATTACK_DAMAGE = getAttribute("attack_damage");
    Attribute ATTACK_KNOCKBACK = getAttribute("attack_knockback");
    Attribute ATTACK_SPEED = getAttribute("attack_speed");
    Attribute ARMOR = getAttribute("armor");
    Attribute ARMOR_TOUGHNESS = getAttribute("armor_toughness");
    Attribute FALL_DAMAGE_MULTIPLIER = getAttribute("fall_damage_multiplier");
    Attribute LUCK = getAttribute("luck");
    Attribute MAX_ABSORPTION = getAttribute("max_absorption");
    Attribute SAFE_FALL_DISTANCE = getAttribute("safe_fall_distance");
    Attribute SCALE = getAttribute("scale");
    Attribute STEP_HEIGHT = getAttribute("step_height");
    Attribute GRAVITY = getAttribute("gravity");
    Attribute JUMP_STRENGTH = getAttribute("jump_strength");
    Attribute BURNING_TIME = getAttribute("burning_time");
    Attribute CAMERA_DISTANCE = getAttribute("camera_distance");
    Attribute EXPLOSION_KNOCKBACK_RESISTANCE = getAttribute("explosion_knockback_resistance");
    Attribute MOVEMENT_EFFICIENCY = getAttribute("movement_efficiency");
    Attribute OXYGEN_BONUS = getAttribute("oxygen_bonus");
    Attribute WATER_MOVEMENT_EFFICIENCY = getAttribute("water_movement_efficiency");
    Attribute TEMPT_RANGE = getAttribute("tempt_range");
    Attribute BLOCK_INTERACTION_RANGE = getAttribute("block_interaction_range");
    Attribute ENTITY_INTERACTION_RANGE = getAttribute("entity_interaction_range");
    Attribute BLOCK_BREAK_SPEED = getAttribute("block_break_speed");
    Attribute MINING_EFFICIENCY = getAttribute("mining_efficiency");
    Attribute SNEAKING_SPEED = getAttribute("sneaking_speed");
    Attribute SUBMERGED_MINING_SPEED = getAttribute("submerged_mining_speed");
    Attribute SWEEPING_DAMAGE_RATIO = getAttribute("sweeping_damage_ratio");
    Attribute SPAWN_REINFORCEMENTS = getAttribute("spawn_reinforcements");
    Attribute WAYPOINT_TRANSMIT_RANGE = getAttribute("waypoint_transmit_range");
    Attribute WAYPOINT_RECEIVE_RANGE = getAttribute("waypoint_receive_range");

    @NotNull
    private static Attribute getAttribute(@NotNull @Value String key) {
        return Registry.ATTRIBUTE.getOrThrow(Key.key("minecraft", key));
    }

    @NotNull
    Attribute.Sentiment getSentiment();

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static Attribute valueOf(@NotNull String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        Attribute attribute = key == null ? null : Bukkit.getUnsafe().get(RegistryKey.ATTRIBUTE, key);
        Preconditions.checkArgument(attribute != null, "No attribute found with the name %s", name);
        return attribute;
    }

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    @ScheduledForRemoval(inVersion = "1.22")
    static Attribute[] values() {
        return Registry.ATTRIBUTE.stream().toArray(Attribute[]::new);
    }

    public static enum Sentiment {
        POSITIVE,
        NEUTRAL,
        NEGATIVE;
    }
}
