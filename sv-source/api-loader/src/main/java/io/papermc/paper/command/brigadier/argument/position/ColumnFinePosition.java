package io.papermc.paper.command.brigadier.argument.position;

import io.papermc.paper.math.FinePosition;
import io.papermc.paper.math.Position;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public interface ColumnFinePosition {
    double x();

    double z();

    default FinePosition toPosition(double y) {
        return Position.fine(this.x(), y, this.z());
    }
}
