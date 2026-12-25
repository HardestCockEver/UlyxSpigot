package io.papermc.paper.datacomponent.item;

import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.damage.DamageType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface DamageResistant {
    @Contract(value = "_ -> new", pure = true)
    static DamageResistant damageResistant(TagKey<DamageType> types) {
        return ItemComponentTypesBridge.bridge().damageResistant(types);
    }

    @Contract(value = "-> new", pure = true)
    TagKey<DamageType> types();
}
