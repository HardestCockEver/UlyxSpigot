package org.bukkit.inventory.meta.tags;

import org.jetbrains.annotations.NotNull;

@Deprecated(since = "1.14", forRemoval = true)
public interface ItemTagAdapterContext {
    @NotNull
    CustomItemTagContainer newTagContainer();
}
