package org.bukkit.inventory.meta.tags;

import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(since = "1.14", forRemoval = true)
public interface CustomItemTagContainer {
    <T, Z> void setCustomTag(@NotNull NamespacedKey var1, @NotNull ItemTagType<T, Z> var2, @NotNull Z var3);

    <T, Z> boolean hasCustomTag(@NotNull NamespacedKey var1, @NotNull ItemTagType<T, Z> var2);

    @Nullable
    <T, Z> Z getCustomTag(@NotNull NamespacedKey var1, @NotNull ItemTagType<T, Z> var2);

    void removeCustomTag(@NotNull NamespacedKey var1);

    boolean isEmpty();

    @NotNull
    ItemTagAdapterContext getAdapterContext();
}
