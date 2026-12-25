package org.bukkit.block;

import io.papermc.paper.math.Position;
import org.jetbrains.annotations.NotNull;

public interface SculkCatalyst extends TileState {
    void bloom(@NotNull Block var1, int var2);

    void bloom(@NotNull Position var1, int var2);
}
