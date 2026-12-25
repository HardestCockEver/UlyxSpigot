package org.bukkit.enchantments;

import org.jetbrains.annotations.NotNull;

@Deprecated(since = "1.20.3", forRemoval = true)
public abstract class EnchantmentWrapper extends Enchantment {
    protected EnchantmentWrapper() {
    }

    @NotNull
    public Enchantment getEnchantment() {
        return this;
    }
}
