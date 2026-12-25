package com.destroystokyo.paper.loottable;

import org.bukkit.entity.Entity;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface LootableEntityInventory extends LootableInventory {
    Entity getEntity();
}
