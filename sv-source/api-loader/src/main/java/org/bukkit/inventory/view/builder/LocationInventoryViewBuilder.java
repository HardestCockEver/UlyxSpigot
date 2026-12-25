package org.bukkit.inventory.view.builder;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.Nullable;

@Experimental
public interface LocationInventoryViewBuilder<V extends InventoryView> extends InventoryViewBuilder<V> {
    LocationInventoryViewBuilder<V> copy();

    LocationInventoryViewBuilder<V> title(@Nullable Component var1);

    LocationInventoryViewBuilder<V> checkReachable(boolean var1);

    LocationInventoryViewBuilder<V> location(Location var1);
}
