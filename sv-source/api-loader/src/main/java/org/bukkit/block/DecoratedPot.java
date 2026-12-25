package org.bukkit.block;

import io.papermc.paper.block.TileStateInventoryHolder;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.DecoratedPotInventory;
import org.bukkit.loot.Lootable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface DecoratedPot extends TileStateInventoryHolder, Lootable {
    void setSherd(@NotNull DecoratedPot.Side var1, @Nullable Material var2);

    @NotNull
    Material getSherd(@NotNull DecoratedPot.Side var1);

    @NotNull
    Map<DecoratedPot.Side, Material> getSherds();

    @Deprecated(since = "1.20.1")
    @NotNull
    List<Material> getShards();

    @NotNull
    DecoratedPotInventory getInventory();

    @NotNull
    DecoratedPotInventory getSnapshotInventory();

    void startWobble(@NotNull DecoratedPot.WobbleStyle var1);

    public static enum Side {
        BACK,
        LEFT,
        RIGHT,
        FRONT;
    }

    public static enum WobbleStyle {
        POSITIVE,
        NEGATIVE;
    }
}
