package io.papermc.paper.entity;

import java.util.Collection;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Unmodifiable;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PlayerGiveResult {
    @Unmodifiable Collection<ItemStack> leftovers();

    @Unmodifiable Collection<Item> drops();
}
