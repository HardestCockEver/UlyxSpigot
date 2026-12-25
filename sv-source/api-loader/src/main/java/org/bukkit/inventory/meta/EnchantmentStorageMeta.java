package org.bukkit.inventory.meta;

import java.util.Map;
import org.bukkit.enchantments.Enchantment;
import org.jetbrains.annotations.NotNull;

public interface EnchantmentStorageMeta extends ItemMeta {
    boolean hasStoredEnchants();

    boolean hasStoredEnchant(@NotNull Enchantment var1);

    int getStoredEnchantLevel(@NotNull Enchantment var1);

    @NotNull
    Map<Enchantment, Integer> getStoredEnchants();

    boolean addStoredEnchant(@NotNull Enchantment var1, int var2, boolean var3);

    boolean removeStoredEnchant(@NotNull Enchantment var1) throws IllegalArgumentException;

    boolean hasConflictingStoredEnchant(@NotNull Enchantment var1);

    @NotNull
    EnchantmentStorageMeta clone();
}
