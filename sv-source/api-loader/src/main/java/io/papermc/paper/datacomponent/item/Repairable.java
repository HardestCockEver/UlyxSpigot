package io.papermc.paper.datacomponent.item;

import io.papermc.paper.registry.set.RegistryKeySet;
import org.bukkit.inventory.ItemType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface Repairable {
    @Contract(value = "_ -> new", pure = true)
    static Repairable repairable(RegistryKeySet<ItemType> types) {
        return ItemComponentTypesBridge.bridge().repairable(types);
    }

    @Contract(value = "-> new", pure = true)
    RegistryKeySet<ItemType> types();
}
