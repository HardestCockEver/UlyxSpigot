package io.papermc.paper.command.brigadier.argument.position;

import io.papermc.paper.math.BlockPosition;
import io.papermc.paper.math.Position;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public interface ColumnBlockPosition {
    int blockX();

    int blockZ();

    default BlockPosition toPosition(int y) {
        return Position.block(this.blockX(), y, this.blockZ());
    }
}
