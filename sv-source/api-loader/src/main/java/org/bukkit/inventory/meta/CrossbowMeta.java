package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface CrossbowMeta extends ItemMeta {
    boolean hasChargedProjectiles();

    @NotNull
    List<ItemStack> getChargedProjectiles();

    void setChargedProjectiles(@Nullable List<ItemStack> var1);

    void addChargedProjectile(@NotNull ItemStack var1);
}
