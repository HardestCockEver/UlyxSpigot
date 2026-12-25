package net.minecraft.world.level.block;

import com.mojang.serialization.MapCodec;
import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData.RespawnData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bukkit.Location;
import org.bukkit.PortalType;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.event.PortalEventResult;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.player.PlayerRespawnEvent.RespawnReason;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class EndPortalBlock extends BaseEntityBlock implements Portal {
    public static final MapCodec<EndPortalBlock> CODEC = simpleCodec(EndPortalBlock::new);
    private static final VoxelShape SHAPE = Block.column(16.0, 6.0, 12.0);

    public MapCodec<EndPortalBlock> codec() {
        return CODEC;
    }

    protected EndPortalBlock(Properties properties) {
        super(properties);
    }

    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TheEndPortalBlockEntity(pos, state);
    }

    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return state.getShape(level, pos);
    }

    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean pastEdges) {
        if (new EntityInsideBlockEvent(entity.getBukkitEntity(), CraftBlock.at(level, pos)).callEvent()) {
            if (!UlyxConfig.isBehaviorDisablePortalHandling() && entity.canUsePortal(false)) {
                EntityPortalEnterEvent event = new EntityPortalEnterEvent(entity.getBukkitEntity(), CraftLocation.toBukkit(pos, level), PortalType.ENDER);
                level.getCraftServer().getPluginManager().callEvent(event);
                if (event.isCancelled()) {
                    return;
                }

                if (!level.isClientSide() && level.dimension() == Level.END && entity instanceof ServerPlayer serverPlayer && !serverPlayer.seenCredits) {
                    if (level.paperConfig().misc.disableEndCredits) {
                        serverPlayer.seenCredits = true;
                        return;
                    }

                    serverPlayer.showEndCredits();
                } else {
                    entity.setAsInsidePortal(this, pos);
                }
            }
        }
    }

    public @Nullable TeleportTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        RespawnData respawnData = level.getRespawnData();
        ResourceKey<Level> resourceKey = level.dimension();
        boolean flag = level.getTypeKey() == LevelStem.END;
        ResourceKey<Level> resourceKey1 = flag ? respawnData.dimension() : Level.END;
        BlockPos blockPos = flag ? respawnData.pos() : ServerLevel.END_SPAWN_POINT;
        ServerLevel level1 = level.getServer().getLevel(resourceKey1);
        if (level1 == null) {
            return null;
        } else {
            Vec3 bottomCenter = blockPos.getBottomCenter();
            float f;
            float f1;
            Set<Relative> set;
            if (!flag) {
                EndPlatformFeature.createEndPlatform(level1, BlockPos.containing(bottomCenter).below(), true, entity);
                f = Direction.WEST.toYRot();
                f1 = 0.0F;
                set = Relative.union(new Set[]{Relative.DELTA, Set.of(Relative.X_ROT)});
                if (entity instanceof ServerPlayer) {
                    bottomCenter = bottomCenter.subtract(0.0, 1.0, 0.0);
                }
            } else {
                f = respawnData.yaw();
                f1 = respawnData.pitch();
                set = Relative.union(new Set[]{Relative.DELTA, Relative.ROTATION});
                if (entity instanceof ServerPlayer serverPlayer) {
                    return serverPlayer.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING, RespawnReason.END_PORTAL);
                }

                bottomCenter = entity.adjustSpawnLocation(level1, blockPos).getBottomCenter();
            }

            set.removeAll(Relative.ROTATION);
            float absoluteYaw = !flag ? f : entity.getYRot() + f;
            float absolutePitch = entity.getXRot() + f1;
            PortalEventResult result = CraftEventFactory.handlePortalEvents(
                entity, CraftLocation.toBukkit(bottomCenter, level1, absoluteYaw, absolutePitch), PortalType.ENDER, 0, 0
            );
            if (result == null) {
                return null;
            } else {
                Location to = result.to();
                return new TeleportTransition(
                    ((CraftWorld)to.getWorld()).getHandle(),
                    CraftLocation.toVec3(to),
                    Vec3.ZERO,
                    to.getYaw(),
                    to.getPitch(),
                    set,
                    TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET),
                    TeleportCause.END_PORTAL
                );
            }
        }
    }

    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double d = pos.getX() + random.nextDouble();
        double d1 = pos.getY() + 0.8;
        double d2 = pos.getZ() + random.nextDouble();
        level.addParticle(ParticleTypes.SMOKE, d, d1, d2, 0.0, 0.0, 0.0);
    }

    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return ItemStack.EMPTY;
    }

    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
