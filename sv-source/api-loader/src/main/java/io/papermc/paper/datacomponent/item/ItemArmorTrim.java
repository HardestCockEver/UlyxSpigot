package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemArmorTrim {
    @Contract(value = "_ -> new", pure = true)
    static ItemArmorTrim.Builder itemArmorTrim(ArmorTrim armorTrim) {
        return ItemComponentTypesBridge.bridge().itemArmorTrim(armorTrim);
    }

    @Contract(pure = true)
    ArmorTrim armorTrim();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemArmorTrim> {
        @Contract(value = "_ -> this", mutates = "this")
        ItemArmorTrim.Builder armorTrim(ArmorTrim var1);
    }
}
