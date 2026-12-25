package org.bukkit.inventory.view.builder;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.Merchant;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.Nullable;

@Experimental
public interface MerchantInventoryViewBuilder<V extends InventoryView> extends InventoryViewBuilder<V> {
    MerchantInventoryViewBuilder<V> copy();

    MerchantInventoryViewBuilder<V> title(@Nullable Component var1);

    MerchantInventoryViewBuilder<V> merchant(Merchant var1);

    MerchantInventoryViewBuilder<V> checkReachable(boolean var1);
}
