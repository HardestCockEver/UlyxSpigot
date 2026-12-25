package net.minecraft.world.level.redstone;

import java.util.Locale;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block.UpdateFlags;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.limiters.UlyxRedstoneLimiter;

public interface NeighborUpdater {
    Direction[] UPDATE_ORDER = new Direction[]{Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH};

    void shapeUpdate(Direction var1, BlockState var2, BlockPos var3, BlockPos var4, @UpdateFlags int var5, int var6);

    void neighborChanged(BlockPos var1, Block var2, @Nullable Orientation var3);

    void neighborChanged(BlockState var1, BlockPos var2, Block var3, @Nullable Orientation var4, boolean var5);

    default void updateNeighborsAtExceptFromFacing(BlockPos pos, Block block, @Nullable Direction facing, @Nullable Orientation orientation) {
        for (Direction direction : UPDATE_ORDER) {
            if (direction != facing) {
                this.neighborChanged(pos.relative(direction), block, null);
            }
        }
    }

    static void executeShapeUpdate(
        LevelAccessor level, Direction direction, BlockPos pos, BlockPos neighborPos, BlockState neighborState, @UpdateFlags int flags, int recursionLeft
    ) {
        BlockState blockState = level.getBlockState(pos);
        if ((flags & 128) == 0 || !blockState.is(Blocks.REDSTONE_WIRE)) {
            BlockState blockState1 = blockState.updateShape(level, level, pos, direction, neighborPos, neighborState, level.getRandom());
            Block.updateOrDestroy(blockState, blockState1, level, pos, flags, recursionLeft);
        }
    }

    static void executeUpdate(Level level, BlockState state, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        executeUpdate(level, state, pos, neighborBlock, orientation, movedByPiston, pos);
    }

    static void executeUpdate(
        Level level, BlockState state, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston, BlockPos sourcePos
    ) {
        if (UlyxRedstoneLimiter.tryAcquireRedstone(level, state, neighborBlock)) {
            try {
                BlockPhysicsEvent event = new BlockPhysicsEvent(CraftBlock.at(level, pos), CraftBlockData.fromData(state), CraftBlock.at(level, sourcePos));
                level.getCraftServer().getPluginManager().callEvent(event);
                if (event.isCancelled()) {
                    return;
                }

                state.handleNeighborChanged(level, pos, neighborBlock, orientation, movedByPiston);
            } catch (StackOverflowError var10) {
                Level.lastPhysicsProblem = pos.immutable();
            } catch (Throwable var11) {
                CrashReport crashReport = CrashReport.forThrowable(var11, "Exception while updating neighbours");
                CrashReportCategory crashReportCategory = crashReport.addCategory("Block being updated");
                crashReportCategory.setDetail(
                    "Source block type",
                    () -> {
                        try {
                            return String.format(
                                Locale.ROOT,
                                "ID #%s (%s // %s)",
                                BuiltInRegistries.BLOCK.getKey(neighborBlock),
                                neighborBlock.getDescriptionId(),
                                neighborBlock.getClass().getCanonicalName()
                            );
                        } catch (Throwable var2x) {
                            return "ID #" + BuiltInRegistries.BLOCK.getKey(neighborBlock);
                        }
                    }
                );
                CrashReportCategory.populateBlockDetails(crashReportCategory, level, pos, state);
                throw new ReportedException(crashReport);
            }
        }
    }
}
