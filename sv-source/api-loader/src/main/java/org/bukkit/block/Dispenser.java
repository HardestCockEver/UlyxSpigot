package org.bukkit.block;

import com.destroystokyo.paper.loottable.LootableBlockInventory;
import org.bukkit.Nameable;
import org.bukkit.projectiles.BlockProjectileSource;
import org.jetbrains.annotations.Nullable;

public interface Dispenser extends Container, Nameable, LootableBlockInventory {
    @Nullable
    BlockProjectileSource getBlockProjectileSource();

    boolean dispense();
}
