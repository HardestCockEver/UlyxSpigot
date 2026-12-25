package org.bukkit.potion;

import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import io.papermc.paper.world.flag.FeatureDependant;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Translatable;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public abstract class PotionEffectType implements Keyed, Translatable, net.kyori.adventure.translation.Translatable, FeatureDependant {
    private static final BiMap<Integer, PotionEffectType> ID_MAP = HashBiMap.create();
    public static final PotionEffectType SPEED = getPotionEffectType(1, "speed");
    public static final PotionEffectType SLOWNESS = getPotionEffectType(2, "slowness");
    public static final PotionEffectType HASTE = getPotionEffectType(3, "haste");
    public static final PotionEffectType MINING_FATIGUE = getPotionEffectType(4, "mining_fatigue");
    public static final PotionEffectType STRENGTH = getPotionEffectType(5, "strength");
    public static final PotionEffectType INSTANT_HEALTH = getPotionEffectType(6, "instant_health");
    public static final PotionEffectType INSTANT_DAMAGE = getPotionEffectType(7, "instant_damage");
    public static final PotionEffectType JUMP_BOOST = getPotionEffectType(8, "jump_boost");
    public static final PotionEffectType NAUSEA = getPotionEffectType(9, "nausea");
    public static final PotionEffectType REGENERATION = getPotionEffectType(10, "regeneration");
    public static final PotionEffectType RESISTANCE = getPotionEffectType(11, "resistance");
    public static final PotionEffectType FIRE_RESISTANCE = getPotionEffectType(12, "fire_resistance");
    public static final PotionEffectType WATER_BREATHING = getPotionEffectType(13, "water_breathing");
    public static final PotionEffectType INVISIBILITY = getPotionEffectType(14, "invisibility");
    public static final PotionEffectType BLINDNESS = getPotionEffectType(15, "blindness");
    public static final PotionEffectType NIGHT_VISION = getPotionEffectType(16, "night_vision");
    public static final PotionEffectType HUNGER = getPotionEffectType(17, "hunger");
    public static final PotionEffectType WEAKNESS = getPotionEffectType(18, "weakness");
    public static final PotionEffectType POISON = getPotionEffectType(19, "poison");
    public static final PotionEffectType WITHER = getPotionEffectType(20, "wither");
    public static final PotionEffectType HEALTH_BOOST = getPotionEffectType(21, "health_boost");
    public static final PotionEffectType ABSORPTION = getPotionEffectType(22, "absorption");
    public static final PotionEffectType SATURATION = getPotionEffectType(23, "saturation");
    public static final PotionEffectType GLOWING = getPotionEffectType(24, "glowing");
    public static final PotionEffectType LEVITATION = getPotionEffectType(25, "levitation");
    public static final PotionEffectType LUCK = getPotionEffectType(26, "luck");
    public static final PotionEffectType UNLUCK = getPotionEffectType(27, "unluck");
    public static final PotionEffectType SLOW_FALLING = getPotionEffectType(28, "slow_falling");
    public static final PotionEffectType CONDUIT_POWER = getPotionEffectType(29, "conduit_power");
    public static final PotionEffectType DOLPHINS_GRACE = getPotionEffectType(30, "dolphins_grace");
    public static final PotionEffectType BAD_OMEN = getPotionEffectType(31, "bad_omen");
    public static final PotionEffectType HERO_OF_THE_VILLAGE = getPotionEffectType(32, "hero_of_the_village");
    public static final PotionEffectType DARKNESS = getPotionEffectType(33, "darkness");
    public static final PotionEffectType TRIAL_OMEN = getPotionEffectType(34, "trial_omen");
    public static final PotionEffectType RAID_OMEN = getPotionEffectType(35, "raid_omen");
    public static final PotionEffectType WIND_CHARGED = getPotionEffectType(36, "wind_charged");
    public static final PotionEffectType WEAVING = getPotionEffectType(37, "weaving");
    public static final PotionEffectType OOZING = getPotionEffectType(38, "oozing");
    public static final PotionEffectType INFESTED = getPotionEffectType(39, "infested");
    public static final PotionEffectType BREATH_OF_THE_NAUTILUS = getPotionEffectType(40, "breath_of_the_nautilus");

    @NotNull
    private static PotionEffectType getPotionEffectType(int typeId, @NotNull @Value String key) {
        PotionEffectType potionEffectType = Registry.MOB_EFFECT.getOrThrow(Key.key("minecraft", key));
        if (typeId > 0) {
            ID_MAP.put(typeId, potionEffectType);
        }

        return potionEffectType;
    }

    @NotNull
    public abstract PotionEffect createEffect(int var1, int var2);

    public abstract boolean isInstant();

    @NotNull
    public abstract PotionEffectTypeCategory getCategory();

    @NotNull
    public abstract Color getColor();

    @Deprecated(since = "1.14", forRemoval = true)
    public abstract double getDurationModifier();

    @Deprecated(since = "1.6.2", forRemoval = true)
    public abstract int getId();

    @Deprecated(since = "1.20.3")
    @NotNull
    public abstract String getName();

    @Deprecated(since = "1.20.3")
    @Contract("null -> null")
    @Nullable
    public static PotionEffectType getByKey(@Nullable NamespacedKey key) {
        return key == null ? null : Registry.MOB_EFFECT.get(key);
    }

    @Internal
    @Nullable
    public static PotionEffectType getById(int id) {
        PotionEffectType type = (PotionEffectType)ID_MAP.get(id);
        if (type != null) {
            return type;
        } else {
            for (PotionEffectType other : Registry.MOB_EFFECT) {
                if (other.getId() == id) {
                    ID_MAP.put(id, other);
                    return other;
                }
            }

            return null;
        }
    }

    @Deprecated(since = "1.20.3")
    @Nullable
    public static PotionEffectType getByName(@NotNull String name) {
        Preconditions.checkArgument(name != null, "name cannot be null");
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key == null ? null : Registry.MOB_EFFECT.get(key);
    }

    @Deprecated(since = "1.20.3")
    @NotNull
    public static PotionEffectType[] values() {
        return Registry.MOB_EFFECT.stream().toArray(PotionEffectType[]::new);
    }

    @NotNull
    public abstract Map<Attribute, AttributeModifier> getEffectAttributes();

    public abstract double getAttributeModifierAmount(@NotNull Attribute var1, int var2);

    @NotNull
    public abstract PotionEffectType.Category getEffectCategory();

    public static enum Category {
        BENEFICIAL(NamedTextColor.BLUE),
        HARMFUL(NamedTextColor.RED),
        NEUTRAL(NamedTextColor.BLUE);

        private final TextColor color;

        private Category(TextColor color) {
            this.color = color;
        }

        @NotNull
        public TextColor getColor() {
            return this.color;
        }
    }
}
