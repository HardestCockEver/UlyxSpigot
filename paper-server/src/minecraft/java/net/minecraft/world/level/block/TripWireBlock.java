package net.minecraft.world.level.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.Cancellable;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.plugin.PluginManager;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class TripWireBlock extends Block {
    public static final MapCodec<TripWireBlock> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(BuiltInRegistries.BLOCK.byNameCodec().fieldOf("hook").forGetter(tripwire -> tripwire.hook), propertiesCodec())
            .apply(instance, TripWireBlock::new)
    );
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty ATTACHED = BlockStateProperties.ATTACHED;
    public static final BooleanProperty DISARMED = BlockStateProperties.DISARMED;
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    private static final Map<Direction, BooleanProperty> PROPERTY_BY_DIRECTION = CrossCollisionBlock.PROPERTY_BY_DIRECTION;
    private static final VoxelShape SHAPE_ATTACHED = Block.column(16.0, 1.0, 2.5);
    private static final VoxelShape SHAPE_NOT_ATTACHED = Block.column(16.0, 0.0, 8.0);
    private static final int RECHECK_PERIOD = 10;
    private final Block hook;

    public MapCodec<TripWireBlock> codec() {
        return CODEC;
    }

    public TripWireBlock(Block hook, Properties properties) {
        super(properties);
        this.registerDefaultState(
            (BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)super.stateDefinition.any())
                                        .setValue(POWERED, false))
                                    .setValue(ATTACHED, false))
                                .setValue(DISARMED, false))
                            .setValue(NORTH, false))
                        .setValue(EAST, false))
                    .setValue(SOUTH, false))
                .setValue(WEST, false)
        );
        this.hook = hook;
    }

    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(ATTACHED) ? SHAPE_ATTACHED : SHAPE_NOT_ATTACHED;
    }

    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            return this.defaultBlockState();
        } else {
            BlockGetter level = context.getLevel();
            BlockPos clickedPos = context.getClickedPos();
            return (BlockState)((BlockState)((BlockState)((BlockState)this.defaultBlockState()
                            .setValue(NORTH, this.shouldConnectTo(level.getBlockState(clickedPos.north()), Direction.NORTH)))
                        .setValue(EAST, this.shouldConnectTo(level.getBlockState(clickedPos.east()), Direction.EAST)))
                    .setValue(SOUTH, this.shouldConnectTo(level.getBlockState(clickedPos.south()), Direction.SOUTH)))
                .setValue(WEST, this.shouldConnectTo(level.getBlockState(clickedPos.west()), Direction.WEST));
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
        if (GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            return state;
        } else {
            return direction.getAxis().isHorizontal()
                ? (BlockState)state.setValue((Property)PROPERTY_BY_DIRECTION.get(direction), this.shouldConnectTo(neighborState, direction))
                : super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
        }
    }

    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            if (!oldState.is(state.getBlock())) {
                this.updateSource(level, pos, state);
            }
        }
    }

    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (!GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            if (!movedByPiston) {
                this.updateSource(level, pos, (BlockState)state.setValue(POWERED, true));
            }
        }
    }

    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (GlobalConfiguration.get().blockUpdates.disableTripwireUpdates && !UlyxConfig.isFixesAllowTripwireDisarmingExploit()) {
            return state;
        } else {
            if (!level.isClientSide() && !player.getMainHandItem().isEmpty() && player.getMainHandItem().is(Items.SHEARS)) {
                level.setBlock(pos, (BlockState)state.setValue(DISARMED, true), 260);
                level.gameEvent(player, GameEvent.SHEAR, pos);
            }

            return super.playerWillDestroy(level, pos, state, player);
        }
    }

    private void updateSource(Level level, BlockPos pos, BlockState state) {
        if (!GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            for (Direction direction : new Direction[]{Direction.SOUTH, Direction.WEST}) {
                for (int i = 1; i < 42; i++) {
                    BlockPos blockPos = pos.relative(direction, i);
                    BlockState blockState = level.getBlockState(blockPos);
                    if (blockState.is(this.hook)) {
                        if (blockState.getValue(TripWireHookBlock.FACING) == direction.getOpposite()) {
                            TripWireHookBlock.calculateState(level, blockPos, blockState, false, true, i, state);
                        }
                        break;
                    }

                    if (!blockState.is(this)) {
                        break;
                    }
                }
            }
        }
    }

    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return state.getShape(level, pos);
    }

    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean pastEdges) {
        if (!GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            if (new EntityInsideBlockEvent(entity.getBukkitEntity(), CraftBlock.at(level, pos)).callEvent()) {
                if (!level.isClientSide() && !(Boolean)state.getValue(POWERED)) {
                    this.checkPressed(level, pos, List.of(entity));
                }
            }
        }
    }

    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!GlobalConfiguration.get().blockUpdates.disableTripwireUpdates) {
            if ((Boolean)level.getBlockState(pos).getValue(POWERED)) {
                this.checkPressed(level, pos);
            }
        }
    }

    private void checkPressed(Level level, BlockPos pos) {
        BlockState blockState = level.getBlockState(pos);
        List<? extends Entity> entities = level.getEntities(null, blockState.getShape(level, pos).bounds().move(pos));
        this.checkPressed(level, pos, entities);
    }

    private void checkPressed(Level level, BlockPos pos, List<? extends Entity> entities) {
        BlockState blockState = level.getBlockState(pos);
        boolean poweredValue = (Boolean)blockState.getValue(POWERED);
        boolean flag = false;
        if (!entities.isEmpty()) {
            for (Entity entity : entities) {
                if (!entity.isIgnoringBlockTriggers()) {
                    flag = true;
                    break;
                }
            }
        }

        if (poweredValue != flag && flag && (Boolean)blockState.getValue(ATTACHED)) {
            PluginManager manager = level.getCraftServer().getPluginManager();
            org.bukkit.block.Block block = CraftBlock.at(level, pos);
            boolean allowed = false;

            for (Object object : entities) {
                if (object != null) {
                    Cancellable cancellable;
                    if (object instanceof Player) {
                        cancellable = CraftEventFactory.callPlayerInteractEvent((Player)object, Action.PHYSICAL, pos, null, null, null);
                    } else {
                        if (!(object instanceof Entity)) {
                            continue;
                        }

                        cancellable = new EntityInteractEvent(((Entity)object).getBukkitEntity(), block);
                        manager.callEvent((EntityInteractEvent)cancellable);
                    }

                    if (!cancellable.isCancelled()) {
                        allowed = true;
                        break;
                    }
                }
            }

            if (!allowed) {
                return;
            }
        }

        if (flag != poweredValue) {
            blockState = (BlockState)blockState.setValue(POWERED, flag);
            level.setBlock(pos, blockState, 3);
            this.updateSource(level, pos, blockState);
        }

        if (flag) {
            level.scheduleTick(new BlockPos(pos), this, 10);
        }
    }

    public boolean shouldConnectTo(BlockState state, Direction direction) {
        return state.is(this.hook) ? state.getValue(TripWireHookBlock.FACING) == direction.getOpposite() : state.is(this);
    }

    protected BlockState rotate(BlockState state, Rotation rotation) {
        switch (rotation) {
            case CLOCKWISE_180:
                return (BlockState)((BlockState)((BlockState)((BlockState)state.setValue(NORTH, (Boolean)state.getValue(SOUTH)))
                            .setValue(EAST, (Boolean)state.getValue(WEST)))
                        .setValue(SOUTH, (Boolean)state.getValue(NORTH)))
                    .setValue(WEST, (Boolean)state.getValue(EAST));
            case COUNTERCLOCKWISE_90:
                return (BlockState)((BlockState)((BlockState)((BlockState)state.setValue(NORTH, (Boolean)state.getValue(EAST)))
                            .setValue(EAST, (Boolean)state.getValue(SOUTH)))
                        .setValue(SOUTH, (Boolean)state.getValue(WEST)))
                    .setValue(WEST, (Boolean)state.getValue(NORTH));
            case CLOCKWISE_90:
                return (BlockState)((BlockState)((BlockState)((BlockState)state.setValue(NORTH, (Boolean)state.getValue(WEST)))
                            .setValue(EAST, (Boolean)state.getValue(NORTH)))
                        .setValue(SOUTH, (Boolean)state.getValue(EAST)))
                    .setValue(WEST, (Boolean)state.getValue(SOUTH));
            default:
                return state;
        }
    }

    protected BlockState mirror(BlockState state, Mirror mirror) {
        switch (mirror) {
            case LEFT_RIGHT:
                return (BlockState)((BlockState)state.setValue(NORTH, (Boolean)state.getValue(SOUTH))).setValue(SOUTH, (Boolean)state.getValue(NORTH));
            case FRONT_BACK:
                return (BlockState)((BlockState)state.setValue(EAST, (Boolean)state.getValue(WEST))).setValue(WEST, (Boolean)state.getValue(EAST));
            default:
                return super.mirror(state, mirror);
        }
    }

    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(new Property[]{POWERED, ATTACHED, DISARMED, NORTH, EAST, WEST, SOUTH});
    }
}
