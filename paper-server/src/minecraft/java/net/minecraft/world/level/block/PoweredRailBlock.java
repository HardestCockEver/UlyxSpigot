package net.minecraft.world.level.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.rails.UlyxRailOptimizations;

public class PoweredRailBlock extends BaseRailBlock {
    public static final MapCodec<PoweredRailBlock> CODEC = simpleCodec(PoweredRailBlock::new);
    public static final EnumProperty<RailShape> SHAPE = BlockStateProperties.RAIL_SHAPE_STRAIGHT;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public MapCodec<PoweredRailBlock> codec() {
        return CODEC;
    }

    protected PoweredRailBlock(Properties properties) {
        super(true, properties);
        this.registerDefaultState(
            (BlockState)((BlockState)((BlockState)((BlockState)super.stateDefinition.any()).setValue(SHAPE, RailShape.NORTH_SOUTH)).setValue(POWERED, false))
                .setValue(BaseRailBlock.WATERLOGGED, false)
        );
    }

    protected boolean findPoweredRailSignal(Level level, BlockPos pos, BlockState state, boolean searchForward, int recursionCount) {
        if (recursionCount >= 8) {
            return false;
        } else {
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            boolean flag = true;
            RailShape railShape = (RailShape)state.getValue(SHAPE);
            switch (railShape) {
                case NORTH_SOUTH:
                    if (searchForward) {
                        z++;
                    } else {
                        z--;
                    }
                    break;
                case EAST_WEST:
                    if (searchForward) {
                        x--;
                    } else {
                        x++;
                    }
                    break;
                case ASCENDING_EAST:
                    if (searchForward) {
                        x--;
                    } else {
                        x++;
                        y++;
                        flag = false;
                    }

                    railShape = RailShape.EAST_WEST;
                    break;
                case ASCENDING_WEST:
                    if (searchForward) {
                        x--;
                        y++;
                        flag = false;
                    } else {
                        x++;
                    }

                    railShape = RailShape.EAST_WEST;
                    break;
                case ASCENDING_NORTH:
                    if (searchForward) {
                        z++;
                    } else {
                        z--;
                        y++;
                        flag = false;
                    }

                    railShape = RailShape.NORTH_SOUTH;
                    break;
                case ASCENDING_SOUTH:
                    if (searchForward) {
                        z++;
                        y++;
                        flag = false;
                    } else {
                        z--;
                    }

                    railShape = RailShape.NORTH_SOUTH;
            }

            return this.isSameRailWithPower(level, new BlockPos(x, y, z), searchForward, recursionCount, railShape)
                || flag && this.isSameRailWithPower(level, new BlockPos(x, y - 1, z), searchForward, recursionCount, railShape);
        }
    }

    protected boolean isSameRailWithPower(Level level, BlockPos state, boolean searchForward, int recursionCount, RailShape shape) {
        BlockState blockState = level.getBlockState(state);
        if (!blockState.is(this)) {
            return false;
        } else {
            RailShape railShape = (RailShape)blockState.getValue(SHAPE);
            return (
                    shape != RailShape.EAST_WEST
                        || railShape != RailShape.NORTH_SOUTH && railShape != RailShape.ASCENDING_NORTH && railShape != RailShape.ASCENDING_SOUTH
                )
                && (
                    shape != RailShape.NORTH_SOUTH
                        || railShape != RailShape.EAST_WEST && railShape != RailShape.ASCENDING_EAST && railShape != RailShape.ASCENDING_WEST
                )
                && (Boolean)blockState.getValue(POWERED)
                && (level.hasNeighborSignal(state) || this.findPoweredRailSignal(level, state, blockState, searchForward, recursionCount + 1));
        }
    }

    protected void updateState(BlockState state, Level level, BlockPos pos, Block block) {
        boolean poweredValue = (Boolean)state.getValue(POWERED);
        boolean flag = level.hasNeighborSignal(pos)
            || !UlyxConfig.isPerformanceOptimiseRails() && this.findPoweredRailSignal(level, pos, state, true, 0)
            || !UlyxConfig.isPerformanceOptimiseRails() && this.findPoweredRailSignal(level, pos, state, false, 0);
        if (UlyxConfig.isPerformanceOptimiseRails()) {
            flag = UlyxRailOptimizations.computePoweredState(this, level, pos, state);
        }

        if (flag != poweredValue) {
            int power = flag ? 15 : 0;
            int newPower = CraftEventFactory.callRedstoneChange(level, pos, power, 15 - power).getNewCurrent();
            if (newPower == power) {
                return;
            }

            level.setBlock(pos, (BlockState)state.setValue(POWERED, flag), 3);
            level.updateNeighborsAt(pos.below(), this);
            if (((RailShape)state.getValue(SHAPE)).isSlope()) {
                level.updateNeighborsAt(pos.above(), this);
            }
        }
    }

    public Property<RailShape> getShapeProperty() {
        return SHAPE;
    }

    protected BlockState rotate(BlockState state, Rotation rotation) {
        RailShape railShape = (RailShape)state.getValue(SHAPE);
        RailShape railShape1 = this.rotate(railShape, rotation);
        return (BlockState)state.setValue(SHAPE, railShape1);
    }

    protected BlockState mirror(BlockState state, Mirror mirror) {
        RailShape railShape = (RailShape)state.getValue(SHAPE);
        RailShape railShape1 = this.mirror(railShape, mirror);
        return (BlockState)state.setValue(SHAPE, railShape1);
    }

    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(new Property[]{SHAPE, POWERED, BaseRailBlock.WATERLOGGED});
    }
}
