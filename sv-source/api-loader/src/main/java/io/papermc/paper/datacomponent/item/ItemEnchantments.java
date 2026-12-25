package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.Map;
import org.bukkit.enchantments.Enchantment;
import org.checkerframework.common.value.qual.IntRange;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemEnchantments {
    @Contract(value = "_ -> new", pure = true)
    static ItemEnchantments itemEnchantments(Map<Enchantment, @IntRange(from = 1L, to = 255L) Integer> enchantments) {
        return itemEnchantments().addAll(enchantments).build();
    }

    @Contract(value = "-> new", pure = true)
    static ItemEnchantments.Builder itemEnchantments() {
        return ItemComponentTypesBridge.bridge().enchantments();
    }

    @Contract(pure = true)
    @Unmodifiable Map<Enchantment, @IntRange(from = 1L, to = 255L) Integer> enchantments();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemEnchantments> {
        @Contract(value = "_, _ -> this", mutates = "this")
        ItemEnchantments.Builder add(Enchantment var1, @IntRange(from = 1L, to = 255L) int var2);

        @Contract(value = "_ -> this", mutates = "this")
        ItemEnchantments.Builder addAll(Map<Enchantment, @IntRange(from = 1L, to = 255L) Integer> var1);
    }
}
