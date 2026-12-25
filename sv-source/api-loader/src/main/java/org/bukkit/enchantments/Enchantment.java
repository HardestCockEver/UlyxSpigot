package org.bukkit.enchantments;

import io.papermc.paper.enchantments.EnchantmentRarity;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Translatable;
import org.bukkit.entity.EntityCategory;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

public abstract class Enchantment implements Keyed, Translatable, net.kyori.adventure.translation.Translatable {
    public static final Enchantment PROTECTION = getEnchantment("protection");
    public static final Enchantment FIRE_PROTECTION = getEnchantment("fire_protection");
    public static final Enchantment FEATHER_FALLING = getEnchantment("feather_falling");
    public static final Enchantment BLAST_PROTECTION = getEnchantment("blast_protection");
    public static final Enchantment PROJECTILE_PROTECTION = getEnchantment("projectile_protection");
    public static final Enchantment RESPIRATION = getEnchantment("respiration");
    public static final Enchantment AQUA_AFFINITY = getEnchantment("aqua_affinity");
    public static final Enchantment THORNS = getEnchantment("thorns");
    public static final Enchantment DEPTH_STRIDER = getEnchantment("depth_strider");
    public static final Enchantment FROST_WALKER = getEnchantment("frost_walker");
    public static final Enchantment BINDING_CURSE = getEnchantment("binding_curse");
    public static final Enchantment SHARPNESS = getEnchantment("sharpness");
    public static final Enchantment SMITE = getEnchantment("smite");
    public static final Enchantment BANE_OF_ARTHROPODS = getEnchantment("bane_of_arthropods");
    public static final Enchantment KNOCKBACK = getEnchantment("knockback");
    public static final Enchantment FIRE_ASPECT = getEnchantment("fire_aspect");
    public static final Enchantment LOOTING = getEnchantment("looting");
    public static final Enchantment SWEEPING_EDGE = getEnchantment("sweeping_edge");
    public static final Enchantment EFFICIENCY = getEnchantment("efficiency");
    public static final Enchantment SILK_TOUCH = getEnchantment("silk_touch");
    public static final Enchantment UNBREAKING = getEnchantment("unbreaking");
    public static final Enchantment FORTUNE = getEnchantment("fortune");
    public static final Enchantment POWER = getEnchantment("power");
    public static final Enchantment PUNCH = getEnchantment("punch");
    public static final Enchantment FLAME = getEnchantment("flame");
    public static final Enchantment INFINITY = getEnchantment("infinity");
    public static final Enchantment LUCK_OF_THE_SEA = getEnchantment("luck_of_the_sea");
    public static final Enchantment LURE = getEnchantment("lure");
    public static final Enchantment LOYALTY = getEnchantment("loyalty");
    public static final Enchantment IMPALING = getEnchantment("impaling");
    public static final Enchantment RIPTIDE = getEnchantment("riptide");
    public static final Enchantment CHANNELING = getEnchantment("channeling");
    public static final Enchantment MULTISHOT = getEnchantment("multishot");
    public static final Enchantment QUICK_CHARGE = getEnchantment("quick_charge");
    public static final Enchantment PIERCING = getEnchantment("piercing");
    public static final Enchantment DENSITY = getEnchantment("density");
    public static final Enchantment BREACH = getEnchantment("breach");
    public static final Enchantment WIND_BURST = getEnchantment("wind_burst");
    public static final Enchantment MENDING = getEnchantment("mending");
    public static final Enchantment VANISHING_CURSE = getEnchantment("vanishing_curse");
    public static final Enchantment SOUL_SPEED = getEnchantment("soul_speed");
    public static final Enchantment SWIFT_SNEAK = getEnchantment("swift_sneak");
    public static final Enchantment LUNGE = getEnchantment("lunge");

    @NotNull
    private static Enchantment getEnchantment(@NotNull @Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).getOrThrow(Key.key("minecraft", key));
    }

    @Deprecated(since = "1.13", forRemoval = true)
    @NotNull
    public abstract String getName();

    public abstract int getMaxLevel();

    public abstract int getStartLevel();

    @Deprecated(since = "1.20.5", forRemoval = true)
    @NotNull
    @Contract("-> fail")
    public abstract EnchantmentTarget getItemTarget();

    @Deprecated(since = "1.21")
    public abstract boolean isTreasure();

    public abstract boolean isCursed();

    public abstract boolean conflictsWith(@NotNull Enchantment var1);

    public abstract boolean canEnchantItem(@NotNull ItemStack var1);

    public abstract @NotNull Component displayName(int var1);

    public abstract boolean isTradeable();

    public abstract boolean isDiscoverable();

    public abstract int getMinModifiedCost(int var1);

    public abstract int getMaxModifiedCost(int var1);

    public abstract int getAnvilCost();

    @Deprecated(forRemoval = true, since = "1.20.5")
    @NotNull
    @Contract("-> fail")
    public abstract EnchantmentRarity getRarity();

    @Deprecated(forRemoval = true, since = "1.20.5")
    @Contract("_, _ -> fail")
    public abstract float getDamageIncrease(int var1, @NotNull EntityCategory var2);

    @Deprecated(forRemoval = true, since = "1.21")
    @Contract("_, _ -> fail")
    public abstract float getDamageIncrease(int var1, @NotNull EntityType var2);

    @Deprecated(forRemoval = true, since = "1.21")
    @NotNull
    public Set<EquipmentSlot> getActiveSlots() {
        Set<EquipmentSlotGroup> slots = this.getActiveSlotGroups();
        return Arrays.stream(EquipmentSlot.values()).filter(e -> {
            for (EquipmentSlotGroup group : slots) {
                if (group.test(e)) {
                    return true;
                }
            }

            return false;
        }).collect(Collectors.toSet());
    }

    @NotNull
    public abstract Set<EquipmentSlotGroup> getActiveSlotGroups();

    public abstract @NotNull Component description();

    @Experimental
    public abstract @NotNull RegistryKeySet<ItemType> getSupportedItems();

    @Experimental
    public abstract @Nullable RegistryKeySet<ItemType> getPrimaryItems();

    public abstract int getWeight();

    @Experimental
    public abstract @NotNull RegistryKeySet<Enchantment> getExclusiveWith();

    @Deprecated(forRemoval = true)
    @NotNull
    public abstract String translationKey();

    @Deprecated(since = "1.20.3")
    @Contract("null -> null")
    @Nullable
    public static Enchantment getByKey(@Nullable NamespacedKey key) {
        return key == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
    }

    @Deprecated(since = "1.13")
    @Contract("null -> null")
    @Nullable
    public static Enchantment getByName(@Nullable String name) {
        return name == null ? null : getByKey(NamespacedKey.fromString(name.toLowerCase(Locale.ROOT)));
    }

    @Deprecated(since = "1.20.3")
    @NotNull
    public static Enchantment[] values() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).stream().toArray(Enchantment[]::new);
    }
}
