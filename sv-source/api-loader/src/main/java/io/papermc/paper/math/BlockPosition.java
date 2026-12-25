package io.papermc.paper.math;

import org.bukkit.Axis;
import org.bukkit.block.BlockFace;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public interface BlockPosition extends Position {
    @Override
    default double x() {
        return this.blockX();
    }

    @Override
    default double y() {
        return this.blockY();
    }

    @Override
    default double z() {
        return this.blockZ();
    }

    @Override
    default boolean isBlock() {
        return true;
    }

    @Override
    default boolean isFine() {
        return false;
    }

    @Override
    default BlockPosition toBlock() {
        return this;
    }

    default BlockPosition offset(int x, int y, int z) {
        return (BlockPosition)(x == 0 && y == 0 && z == 0 ? this : new BlockPositionImpl(this.blockX() + x, this.blockY() + y, this.blockZ() + z));
    }

    @Override
    default FinePosition offset(double x, double y, double z) {
        return new FinePositionImpl(this.blockX() + x, this.blockY() + y, this.blockZ() + z);
    }

    @Contract(value = "_ -> new", pure = true)
    default BlockPosition offset(BlockFace blockFace) {
        return this.offset(blockFace, 1);
    }

    @Contract(pure = true)
    default BlockPosition offset(BlockFace blockFace, int amount) {
        return (BlockPosition)(amount == 0
            ? this
            : new BlockPositionImpl(
                this.blockX() + blockFace.getModX() * amount, this.blockY() + blockFace.getModY() * amount, this.blockZ() + blockFace.getModZ() * amount
            ));
    }

    @Contract(pure = true)
    default BlockPosition offset(Axis axis, int amount) {
        Object var10000;
        if (amount == 0) {
            var10000 = this;
        } else {
            switch (axis) {
                case X:
                    var10000 = new BlockPositionImpl(this.blockX() + amount, this.blockY(), this.blockZ());
                    break;
                case Y:
                    var10000 = new BlockPositionImpl(this.blockX(), this.blockY() + amount, this.blockZ());
                    break;
                case Z:
                    var10000 = new BlockPositionImpl(this.blockX(), this.blockY(), this.blockZ() + amount);
                    break;
                default:
                    throw new MatchException(null, null);
            }
        }

        return (BlockPosition)var10000;
    }
}
