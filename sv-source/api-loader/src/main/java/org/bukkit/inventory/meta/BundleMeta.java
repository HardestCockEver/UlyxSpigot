package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BundleMeta extends ItemMeta {
    boolean hasItems();

    @NotNull
    List<ItemStack> getItems();

    void setItems(@Nullable List<ItemStack> var1);

    void addItem(@NotNull ItemStack var1);
}
