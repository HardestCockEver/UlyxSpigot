package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.set.RegistryKeySet;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@Experimental
@NonExtendable
public interface EnchantmentRegistryEntry {
    Component description();

    RegistryKeySet<ItemType> supportedItems();

    @Nullable RegistryKeySet<ItemType> primaryItems();

    @Range(from = 1L, to = 1024L) int weight();

    @Range(from = 1L, to = 255L) int maxLevel();

    EnchantmentRegistryEntry.EnchantmentCost minimumCost();

    EnchantmentRegistryEntry.EnchantmentCost maximumCost();

    @Range(from = 0L, to = 2147483647L) int anvilCost();

    @Unmodifiable List<EquipmentSlotGroup> activeSlots();

    RegistryKeySet<Enchantment> exclusiveWith();

    @Experimental
    @NonExtendable
    public interface Builder extends EnchantmentRegistryEntry, RegistryBuilder<Enchantment> {
        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder description(Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder supportedItems(RegistryKeySet<ItemType> var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder primaryItems(@Nullable RegistryKeySet<ItemType> var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder weight(@Range(from = 1L, to = 1024L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder maxLevel(@Range(from = 1L, to = 255L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder minimumCost(EnchantmentRegistryEntry.EnchantmentCost var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder maximumCost(EnchantmentRegistryEntry.EnchantmentCost var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder anvilCost(@Range(from = 0L, to = 2147483647L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        default EnchantmentRegistryEntry.Builder activeSlots(EquipmentSlotGroup... activeSlots) {
            return this.activeSlots(List.of(activeSlots));
        }

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder activeSlots(Iterable<EquipmentSlotGroup> var1);

        @Contract(value = "_ -> this", mutates = "this")
        EnchantmentRegistryEntry.Builder exclusiveWith(RegistryKeySet<Enchantment> var1);
    }

    public interface EnchantmentCost {
        int baseCost();

        int additionalPerLevelCost();

        @Contract(value = "_,_ -> new", pure = true)
        static EnchantmentRegistryEntry.EnchantmentCost of(int baseCost, int additionalPerLevelCost) {
            record Impl(int baseCost, int additionalPerLevelCost) implements EnchantmentRegistryEntry.EnchantmentCost {
            }

            return new Impl(baseCost, additionalPerLevelCost);
        }
    }
}
