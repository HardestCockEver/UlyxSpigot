package net.minecraft.world.level.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class SugarCaneBlock extends Block {
    public static final MapCodec<SugarCaneBlock> CODEC = simpleCodec(SugarCaneBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_15;
    private static final VoxelShape SHAPE = Block.column(12.0, 0.0, 16.0);

    public MapCodec<SugarCaneBlock> codec() {
        return CODEC;
    }

    protected SugarCaneBlock(Properties properties) {
        super(properties);
        this.registerDefaultState((BlockState)((BlockState)super.stateDefinition.any()).setValue(AGE, 0));
    }

    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isEmptyBlock(pos.above())) {
            int i = 1;

            while (level.getBlockState(pos.below(i)).is(this)) {
                i++;
            }

            if (i < level.paperConfig().maxGrowthHeight.reeds) {
                int ageValue = (Integer)state.getValue(AGE);
                int modifier = level.spigotConfig.caneModifier;
                if (ageValue < 15 && (modifier == 100 || !(random.nextFloat() < modifier / 1600.0F))) {
                    if (modifier == 100 || random.nextFloat() < modifier / 1600.0F) {
                        level.setBlock(pos, (BlockState)state.setValue(AGE, ageValue + 1), 260);
                    }
                } else {
                    CraftEventFactory.handleBlockGrowEvent(level, pos.above(), this.defaultBlockState(), 3);
                    level.setBlock(pos, (BlockState)state.setValue(AGE, 0), 260);
                }
            }
        }
    }

    protected BlockState updateShape(
        BlockState state,
        LevelReader level,
        ScheduledTickAccess scheduledTickAccess,
        BlockPos pos,
        Direction direction,
        BlockPos neighborPos,
        BlockState neighborState,
        RandomSource random
    ) {
        if (!state.canSurvive(level, pos)) {
            scheduledTickAccess.scheduleTick(pos, this, 1);
        }

        return super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState support = level.getBlockState(below);
        if (support.is(this)) {
            return true;
        }
        if (!support.is(BlockTags.DIRT) && !support.is(BlockTags.SAND)) {
            return false;
        }
        if (UlyxConfig.isPerformanceAlwaysMoistSugarcane()) {
            return true;
        }

        for (Direction direction : Plane.HORIZONTAL) {
            BlockState neighbor = level.getBlockState(below.relative(direction));
            if (neighbor.getFluidState().is(FluidTags.WATER) || neighbor.is(Blocks.FROSTED_ICE)) {
                return true;
            }
        }
        return false;
    }

    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(new Property[]{AGE});
    }
}
