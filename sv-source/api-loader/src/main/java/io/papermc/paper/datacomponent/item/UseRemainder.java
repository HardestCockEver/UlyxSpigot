package io.papermc.paper.datacomponent.item;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface UseRemainder {
    @Contract(value = "_ -> new", pure = true)
    static UseRemainder useRemainder(ItemStack itemStack) {
        return ItemComponentTypesBridge.bridge().useRemainder(itemStack);
    }

    @Contract(value = "-> new", pure = true)
    ItemStack transformInto();
}
