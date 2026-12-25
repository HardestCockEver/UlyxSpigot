package net.minecraft.world.level.block;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import io.papermc.paper.event.entity.EntityPortalReadyEvent;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.BlockUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.BlockUtil.FoundRectangle;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Portal.Transition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.portal.TeleportTransition.PostTeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.PortalType;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.event.PortalEventResult;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class NetherPortalBlock extends Block implements Portal {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final MapCodec<NetherPortalBlock> CODEC = simpleCodec(NetherPortalBlock::new);
    public static final EnumProperty<Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    private static final Map<Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(Block.column(4.0, 16.0, 0.0, 16.0));

    public MapCodec<NetherPortalBlock> codec() {
        return CODEC;
    }

    public NetherPortalBlock(Properties properties) {
        super(properties);
        this.registerDefaultState((BlockState)((BlockState)super.stateDefinition.any()).setValue(AXIS, Axis.X));
    }

    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS));
    }

    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.spigotConfig.enableZombiePigmenPortalSpawns
            && level.isSpawningMonsters()
            && (Boolean)level.environmentAttributes().getValue(EnvironmentAttributes.NETHER_PORTAL_SPAWNS_PIGLINS, pos)
            && random.nextInt(2000) < level.getDifficulty().getId()
            && level.anyPlayerCloseEnoughForSpawning(pos)) {
            while (level.getBlockState(pos).is(this)) {
                pos = pos.below();
            }

            if (level.getBlockState(pos).isValidSpawn(level, pos, EntityType.ZOMBIFIED_PIGLIN)) {
                Entity entity = EntityType.ZOMBIFIED_PIGLIN.spawn(level, pos.above(), EntitySpawnReason.STRUCTURE, SpawnReason.NETHER_PORTAL);
                if (entity != null) {
                    entity.setPortalCooldown();
                    entity.fromNetherPortal = true;
                    if (level.paperConfig().entities.behavior.nerfPigmenFromNetherPortals) {
                        ((Mob)entity).aware = false;
                    }

                    Entity vehicle = entity.getVehicle();
                    if (vehicle != null) {
                        vehicle.setPortalCooldown();
                    }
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
        Axis axis = direction.getAxis();
        Axis axis1 = (Axis)state.getValue(AXIS);
        boolean flag = axis1 != axis && axis.isHorizontal();
        return !flag && !neighborState.is(this) && !PortalShape.findAnyShape(level, pos, axis1).isComplete()
            ? Blocks.AIR.defaultBlockState()
            : super.updateShape(state, level, scheduledTickAccess, pos, direction, neighborPos, neighborState, random);
    }

    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean pastEdges) {
        if (new EntityInsideBlockEvent(entity.getBukkitEntity(), CraftBlock.at(level, pos)).callEvent()) {
            if (!UlyxConfig.isBehaviorDisablePortalHandling() && entity.canUsePortal(false)) {
                EntityPortalEnterEvent event = new EntityPortalEnterEvent(entity.getBukkitEntity(), CraftLocation.toBukkit(pos, level), PortalType.NETHER);
                level.getCraftServer().getPluginManager().callEvent(event);
                if (event.isCancelled()) {
                    return;
                }

                entity.setAsInsidePortal(this, pos);
            }
        }
    }

    public int getPortalTransitionTime(ServerLevel level, Entity entity) {
        return entity instanceof Player player
            ? Math.max(
                0,
                (Integer)level.getGameRules()
                    .get(player.getAbilities().invulnerable ? GameRules.PLAYERS_NETHER_PORTAL_CREATIVE_DELAY : GameRules.PLAYERS_NETHER_PORTAL_DEFAULT_DELAY)
            )
            : 0;
    }

    public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        ResourceKey<Level> resourceKey = level.getTypeKey() == LevelStem.NETHER ? Level.OVERWORLD : Level.NETHER;
        ServerLevel level1 = level.getServer().getLevel(resourceKey);
        EntityPortalReadyEvent portalReadyEvent = new EntityPortalReadyEvent(
            entity.getBukkitEntity(), level1 == null ? null : level1.getWorld(), PortalType.NETHER
        );
        if (!portalReadyEvent.callEvent()) {
            entity.portalProcess = null;
            return null;
        } else {
            level1 = portalReadyEvent.getTargetWorld() == null ? null : ((CraftWorld)portalReadyEvent.getTargetWorld()).getHandle();
            if (level1 == null) {
                return null;
            } else {
                boolean flag = level1.getTypeKey() == LevelStem.NETHER;
                WorldBorder worldBorder = level1.getWorldBorder();
                double teleportationScale = DimensionType.getTeleportationScale(level.dimensionType(), level1.dimensionType());
                BlockPos blockPos = worldBorder.clampToBounds(entity.getX() * teleportationScale, entity.getY(), entity.getZ() * teleportationScale);
                int portalSearchRadius = level1.paperConfig().environment.portalSearchRadius;
                if (entity.level().paperConfig().environment.portalSearchVanillaDimensionScaling && flag) {
                    portalSearchRadius = (int)(portalSearchRadius / level1.dimensionType().coordinateScale());
                }

                PortalEventResult result = CraftEventFactory.handlePortalEvents(
                    entity,
                    CraftLocation.toBukkit(blockPos, level1),
                    PortalType.NETHER,
                    portalSearchRadius,
                    level1.paperConfig().environment.portalCreateRadius
                );
                if (result == null) {
                    return null;
                } else {
                    level1 = ((CraftWorld)result.to().getWorld()).getHandle();
                    worldBorder = level1.getWorldBorder();
                    blockPos = worldBorder.clampToBounds(result.to().getX(), result.to().getY(), result.to().getZ());
                    return this.getExitPortal(level1, entity, pos, blockPos, worldBorder, result);
                }
            }
        }
    }

    private @Nullable TeleportTransition getExitPortal(
        ServerLevel level, Entity entity, BlockPos pos, BlockPos exitPos, WorldBorder worldBorder, PortalEventResult result
    ) {
        Optional<BlockPos> optional = level.getPortalForcer().findClosestPortalPosition(exitPos, worldBorder, result.searchRadius());
        FoundRectangle largestRectangleAround;
        PostTeleportTransition postTeleportTransition;
        if (optional.isPresent()) {
            BlockPos blockPos = optional.get();
            BlockState blockState = level.getBlockState(blockPos);
            largestRectangleAround = BlockUtil.getLargestRectangleAround(
                blockPos,
                (Axis)blockState.getValue(BlockStateProperties.HORIZONTAL_AXIS),
                21,
                Axis.Y,
                21,
                blockPos1 -> level.getBlockState(blockPos1) == blockState
            );
            postTeleportTransition = TeleportTransition.PLAY_PORTAL_SOUND.then(entity1 -> entity1.placePortalTicket(blockPos));
        } else {
            if (!result.canCreatePortal()) {
                return null;
            }

            Axis axis = entity.level().getBlockState(pos).getOptionalValue(AXIS).orElse(Axis.X);
            Optional<FoundRectangle> optional1 = level.getPortalForcer().createPortal(exitPos, axis, entity, result.createRadius());
            if (optional1.isEmpty()) {
                return null;
            }

            largestRectangleAround = optional1.get();
            postTeleportTransition = TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET);
        }

        return getDimensionTransitionFromExit(entity, pos, largestRectangleAround, level, postTeleportTransition);
    }

    private static TeleportTransition getDimensionTransitionFromExit(
        Entity entity, BlockPos pos, FoundRectangle rectangle, ServerLevel level, PostTeleportTransition postTeleportTransition
    ) {
        BlockState blockState = entity.level().getBlockState(pos);
        Axis axis;
        Vec3 relativePortalPosition;
        if (blockState.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
            axis = (Axis)blockState.getValue(BlockStateProperties.HORIZONTAL_AXIS);
            FoundRectangle largestRectangleAround = BlockUtil.getLargestRectangleAround(
                pos, axis, 21, Axis.Y, 21, blockPos -> entity.level().getBlockState(blockPos) == blockState
            );
            relativePortalPosition = entity.getRelativePortalPosition(axis, largestRectangleAround);
        } else {
            axis = Axis.X;
            relativePortalPosition = new Vec3(0.5, 0.0, 0.0);
        }

        return createDimensionTransition(level, rectangle, axis, relativePortalPosition, entity, postTeleportTransition);
    }

    private static TeleportTransition createDimensionTransition(
        ServerLevel level, FoundRectangle rectangle, Axis axis, Vec3 offset, Entity entity, PostTeleportTransition postTeleportTransition
    ) {
        BlockPos blockPos = rectangle.minCorner;
        BlockState blockState = level.getBlockState(blockPos);
        Axis axis1 = blockState.getOptionalValue(BlockStateProperties.HORIZONTAL_AXIS).orElse(Axis.X);
        double d = rectangle.axis1Size;
        double d1 = rectangle.axis2Size;
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        int i = axis == axis1 ? 0 : 90;
        double d2 = dimensions.width() / 2.0 + (d - dimensions.width()) * offset.x();
        double d3 = (d1 - dimensions.height()) * offset.y();
        double d4 = 0.5 + offset.z();
        boolean flag = axis1 == Axis.X;
        Vec3 vec3 = new Vec3(blockPos.getX() + (flag ? d2 : d4), blockPos.getY() + d3, blockPos.getZ() + (flag ? d4 : d2));
        Vec3 vec31 = PortalShape.findCollisionFreePosition(vec3, level, entity, dimensions);
        return new TeleportTransition(
            level, vec31, Vec3.ZERO, i, 0.0F, Relative.union(new Set[]{Relative.DELTA, Relative.ROTATION}), postTeleportTransition, TeleportCause.NETHER_PORTAL
        );
    }

    public Transition getLocalTransition() {
        return Transition.CONFUSION;
    }

    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(100) == 0) {
            level.playLocalSound(
                pos.getX() + 0.5,
                pos.getY() + 0.5,
                pos.getZ() + 0.5,
                SoundEvents.PORTAL_AMBIENT,
                SoundSource.BLOCKS,
                0.5F,
                random.nextFloat() * 0.4F + 0.8F,
                false
            );
        }

        for (int i = 0; i < 4; i++) {
            double d = pos.getX() + random.nextDouble();
            double d1 = pos.getY() + random.nextDouble();
            double d2 = pos.getZ() + random.nextDouble();
            double d3 = (random.nextFloat() - 0.5) * 0.5;
            double d4 = (random.nextFloat() - 0.5) * 0.5;
            double d5 = (random.nextFloat() - 0.5) * 0.5;
            int i1 = random.nextInt(2) * 2 - 1;
            if (!level.getBlockState(pos.west()).is(this) && !level.getBlockState(pos.east()).is(this)) {
                d = pos.getX() + 0.5 + 0.25 * i1;
                d3 = random.nextFloat() * 2.0F * i1;
            } else {
                d2 = pos.getZ() + 0.5 + 0.25 * i1;
                d5 = random.nextFloat() * 2.0F * i1;
            }

            level.addParticle(ParticleTypes.PORTAL, d, d1, d2, d3, d4, d5);
        }
    }

    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return ItemStack.EMPTY;
    }

    protected BlockState rotate(BlockState state, Rotation rotation) {
        switch (rotation) {
            case COUNTERCLOCKWISE_90:
            case CLOCKWISE_90:
                switch ((Axis)state.getValue(AXIS)) {
                    case X:
                        return (BlockState)state.setValue(AXIS, Axis.Z);
                    case Z:
                        return (BlockState)state.setValue(AXIS, Axis.X);
                    default:
                        return state;
                }
            default:
                return state;
        }
    }

    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(new Property[]{AXIS});
    }
}
