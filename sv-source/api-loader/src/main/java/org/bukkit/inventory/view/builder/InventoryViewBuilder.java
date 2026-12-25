package org.bukkit.inventory.view.builder;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.Nullable;

@Experimental
public interface InventoryViewBuilder<V extends InventoryView> {
    InventoryViewBuilder<V> copy();

    InventoryViewBuilder<V> title(@Nullable Component var1);

    V build(HumanEntity var1);
}
