package net.minecraft.world.entity;

import ca.spottedleaf.moonrise.common.util.ThreadUnsafeRandom;
import ca.spottedleaf.moonrise.common.util.TickThread;
import ca.spottedleaf.moonrise.common.util.WorldUtil;
import ca.spottedleaf.moonrise.patches.chunk_system.entity.ChunkSystemEntity;
import ca.spottedleaf.moonrise.patches.chunk_system.level.chunk.ChunkData;
import ca.spottedleaf.moonrise.patches.collisions.CollisionUtil;
import ca.spottedleaf.moonrise.patches.entity_tracker.EntityTrackerEntity;
import com.destroystokyo.paper.event.entity.EntityTeleportEndGatewayEvent;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.collect.UnmodifiableIterator;
import com.google.common.collect.ImmutableList.Builder;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import io.papermc.paper.configuration.type.number.IntOr.Disabled;
import io.papermc.paper.entity.activation.ActivationRange;
import io.papermc.paper.entity.activation.ActivationType;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import io.papermc.paper.event.player.PlayerUntrackEntityEvent;
import io.papermc.paper.util.SizeLimitedSet;
import it.unimi.dsi.fastutil.doubles.DoubleListIterator;
import it.unimi.dsi.fastutil.floats.FloatArraySet;
import it.unimi.dsi.fastutil.floats.FloatArrays;
import it.unimi.dsi.fastutil.floats.FloatSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.Object2DoubleArrayMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.kyori.adventure.util.TriState;
import net.minecraft.CrashReport;
import net.minecraft.CrashReportCategory;
import net.minecraft.ReportedException;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.HoverEvent.EntityTooltipInfo;
import net.minecraft.network.chat.HoverEvent.ShowEntity;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.DataItem;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.util.BlockUtil.FoundRectangle;
import net.minecraft.util.ProblemReporter.PathElement;
import net.minecraft.util.ProblemReporter.ScopedCollector;
import net.minecraft.util.debug.DebugEntityBlockIntersection;
import net.minecraft.util.debug.DebugSubscriptions;
import net.minecraft.util.debug.DebugValueSource;
import net.minecraft.util.debug.DebugValueSource.Registration;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.Nameable;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.InsideBlockEffectApplier.StepBasedCollector;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndGatewayBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HoneyBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityInLevelCallback;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueOutput.ValueOutputList;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Team;
import net.minecraft.world.waypoints.WaypointTransmitter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.World.Environment;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.block.CraftEndGateway;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftItemType;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.craftbukkit.util.CraftVector;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Item;
import org.bukkit.entity.Vehicle;
import org.bukkit.event.entity.EntityAirChangeEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPortalExitEvent;
import org.bukkit.event.entity.EntityPoseChangeEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityUnleashEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.event.entity.EntityUnleashEvent.UnleashReason;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.vehicle.VehicleBlockCollisionEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.vehicle.VehicleExitEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public abstract class Entity
    implements SyncedDataHolder,
    DebugValueSource,
    Nameable,
    ItemOwner,
    SlotProvider,
    EntityAccess,
    ScoreHolder,
    DataComponentGetter,
    ChunkSystemEntity,
    EntityTrackerEntity {
    private static final int CURRENT_LEVEL = 2;
    public static RandomSource SHARED_RANDOM = new Entity.RandomRandomSource();
    public @Nullable SpawnReason spawnReason;
    private volatile @Nullable CraftEntity bukkitEntity;
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String TAG_ID = "id";
    public static final String TAG_UUID = "UUID";
    public static final String TAG_PASSENGERS = "Passengers";
    public static final String TAG_DATA = "data";
    public static final String TAG_POS = "Pos";
    public static final String TAG_MOTION = "Motion";
    public static final String TAG_ROTATION = "Rotation";
    public static final String TAG_PORTAL_COOLDOWN = "PortalCooldown";
    public static final String TAG_NO_GRAVITY = "NoGravity";
    public static final String TAG_AIR = "Air";
    public static final String TAG_ON_GROUND = "OnGround";
    public static final String TAG_FALL_DISTANCE = "fall_distance";
    public static final String TAG_FIRE = "Fire";
    public static final String TAG_SILENT = "Silent";
    public static final String TAG_GLOWING = "Glowing";
    public static final String TAG_INVULNERABLE = "Invulnerable";
    public static final String TAG_CUSTOM_NAME = "CustomName";
    private static final AtomicInteger ENTITY_COUNTER = new AtomicInteger();
    public static final int CONTENTS_SLOT_INDEX = 0;
    public static final int BOARDING_COOLDOWN = 60;
    public static final int TOTAL_AIR_SUPPLY = 300;
    public static final int MAX_ENTITY_TAG_COUNT = 1024;
    private static final Codec<List<String>> TAG_LIST_CODEC = Codec.STRING.sizeLimitedListOf(1024);
    public static final float DELTA_AFFECTED_BY_BLOCKS_BELOW_0_2 = 0.2F;
    public static final double DELTA_AFFECTED_BY_BLOCKS_BELOW_0_5 = 0.500001;
    public static final double DELTA_AFFECTED_BY_BLOCKS_BELOW_1_0 = 0.999999;
    public static final int BASE_TICKS_REQUIRED_TO_FREEZE = 140;
    public static final int FREEZE_HURT_FREQUENCY = 40;
    public static final int BASE_SAFE_FALL_DISTANCE = 3;
    private static final AABB INITIAL_AABB = new AABB(0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
    private static final double WATER_FLOW_SCALE = 0.014;
    private static final double LAVA_FAST_FLOW_SCALE = 0.007;
    private static final double LAVA_SLOW_FLOW_SCALE = 0.0023333333333333335;
    private static final int MAX_BLOCK_ITERATIONS_ALONG_TRAVEL_PER_TICK = 16;
    private static final double MAX_MOVEMENT_RESETTING_TRACE_DISTANCE = 8.0;
    private static double viewScale = 1.0;
    private final EntityType<?> type;
    private boolean requiresPrecisePosition;
    private int id = ENTITY_COUNTER.incrementAndGet();
    public boolean blocksBuilding;
    public ImmutableList<Entity> passengers = ImmutableList.of();
    protected int boardingCooldown;
    private @Nullable Entity vehicle;
    private Level level;
    public double xo;
    public double yo;
    public double zo;
    private Vec3 position;
    private BlockPos blockPosition;
    private ChunkPos chunkPosition;
    private Vec3 deltaMovement = Vec3.ZERO;
    private float yRot;
    private float xRot;
    public float yRotO;
    public float xRotO;
    private AABB bb = INITIAL_AABB;
    public boolean onGround;
    public boolean horizontalCollision;
    public boolean verticalCollision;
    public boolean verticalCollisionBelow;
    public boolean minorHorizontalCollision;
    public boolean hurtMarked;
    protected Vec3 stuckSpeedMultiplier = Vec3.ZERO;
    private Entity.@Nullable RemovalReason removalReason;
    public static final float DEFAULT_BB_WIDTH = 0.6F;
    public static final float DEFAULT_BB_HEIGHT = 1.8F;
    public float moveDist;
    public float flyDist;
    public double fallDistance;
    private float nextStep = 1.0F;
    public double xOld;
    public double yOld;
    public double zOld;
    public boolean noPhysics;
    public final RandomSource random = SHARED_RANDOM;
    public int tickCount;
    private int remainingFireTicks;
    public boolean wasTouchingWater;
    protected Object2DoubleMap<TagKey<Fluid>> fluidHeight = new Object2DoubleArrayMap(2);
    protected boolean wasEyeInWater;
    private final Set<TagKey<Fluid>> fluidOnEyes = new HashSet<>();
    public int invulnerableTime;
    protected boolean firstTick = true;
    protected final SynchedEntityData entityData;
    protected static final EntityDataAccessor<Byte> DATA_SHARED_FLAGS_ID = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.BYTE);
    protected static final int FLAG_ONFIRE = 0;
    private static final int FLAG_SHIFT_KEY_DOWN = 1;
    private static final int FLAG_SPRINTING = 3;
    private static final int FLAG_SWIMMING = 4;
    public static final int FLAG_INVISIBLE = 5;
    protected static final int FLAG_GLOWING = 6;
    protected static final int FLAG_FALL_FLYING = 7;
    private static final EntityDataAccessor<Integer> DATA_AIR_SUPPLY_ID = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<Component>> DATA_CUSTOM_NAME = SynchedEntityData.defineId(
        Entity.class, EntityDataSerializers.OPTIONAL_COMPONENT
    );
    private static final EntityDataAccessor<Boolean> DATA_CUSTOM_NAME_VISIBLE = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SILENT = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_NO_GRAVITY = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Pose> DATA_POSE = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.POSE);
    public static final EntityDataAccessor<Integer> DATA_TICKS_FROZEN = SynchedEntityData.defineId(Entity.class, EntityDataSerializers.INT);
    private EntityInLevelCallback levelCallback = EntityInLevelCallback.NULL;
    private final VecDeltaCodec packetPositionCodec = new VecDeltaCodec();
    public boolean needsSync;
    public @Nullable PortalProcessor portalProcess;
    public int portalCooldown;
    private boolean invulnerable;
    protected UUID uuid = Mth.createInsecureUUID(this.random);
    protected String stringUUID = this.uuid.toString();
    private boolean hasGlowingTag;
    private final Set<String> tags = new SizeLimitedSet(new ObjectOpenHashSet(), 1024);
    private final double[] pistonDeltas = new double[]{0.0, 0.0, 0.0};
    private long pistonDeltasGameTime;
    private EntityDimensions dimensions;
    private float eyeHeight;
    public boolean isInPowderSnow;
    public boolean wasInPowderSnow;
    public Optional<BlockPos> mainSupportingBlockPos = Optional.empty();
    private boolean onGroundNoBlocks = false;
    private float crystalSoundIntensity;
    private int lastCrystalSoundPlayTick;
    public boolean hasVisualFire;
    private Vec3 lastKnownSpeed = Vec3.ZERO;
    private @Nullable Vec3 lastKnownPosition;
    public TriState visualFire = TriState.NOT_SET;
    private @Nullable BlockState inBlockState = null;
    public static final int MAX_MOVEMENTS_HANDELED_PER_TICK = 100;
    private final ArrayDeque<Entity.Movement> movementThisTick = new ArrayDeque<>(100);
    private final List<Entity.Movement> finalMovementsThisTick = new ObjectArrayList();
    private final LongSet visitedBlocks = new LongOpenHashSet();
    private final StepBasedCollector insideEffectCollector = new StepBasedCollector();
    private CustomData customData = CustomData.EMPTY;
    public boolean forceDrops;
    public boolean persist = true;
    public boolean visibleByDefault = true;
    public boolean valid;
    public boolean inWorld = false;
    public boolean generation;
    public int maxAirTicks = this.getDefaultMaxAirSupply();
    public @Nullable ProjectileSource projectileSource;
    public boolean lastDamageCancelled;
    public boolean persistentInvisibility = false;
    public @Nullable BlockPos lastLavaContact;
    public boolean pluginRemoved = false;
    protected int numCollisions = 0;
    public boolean fromNetherPortal;
    public boolean spawnedViaMobSpawner;
    public @Nullable Vec3 origin;
    public @Nullable UUID originWorld;
    public boolean freezeLocked = false;
    public boolean fixedPose = false;
    private final int despawnTime;
    public int totalEntityAge;
    public final MutableBlockPos cachedBlockPos = new MutableBlockPos();
    public boolean activatedPriorityReset = false;
    public int activatedPriority = 1;
    public final ActivationType activationType = ActivationType.activationTypeFor(this);
    public final boolean defaultActivationState;
    public long activatedTick = -2147483648L;
    public boolean isTemporarilyActive;
    public long activatedImmunityTick = -2147483648L;
    private final boolean isHardColliding = this.moonrise$isHardCollidingUncached();
    private FullChunkStatus chunkStatus;
    private ChunkData chunkData;
    private int sectionX = Integer.MIN_VALUE;
    private int sectionY = Integer.MIN_VALUE;
    private int sectionZ = Integer.MIN_VALUE;
    private boolean updatingSectionStatus;
    private ChunkMap.TrackedEntity trackedEntity;
    public final Object posLock = new Object();
    private @Nullable Vec3 moveVector;
    private double moveStartX;
    private double moveStartY;
    private double moveStartZ;
    private final CommandSource commandSource = new CommandSource() {
        public void sendSystemMessage(Component message) {
        }

        public CommandSender getBukkitSender(CommandSourceStack wrapper) {
            return Entity.this.getBukkitEntity();
        }

        public boolean acceptsSuccess() {
            return (Boolean)((ServerLevel)Entity.this.level()).getGameRules().get(GameRules.COMMAND_BLOCK_OUTPUT);
        }

        public boolean acceptsFailure() {
            return true;
        }

        public boolean shouldInformAdmins() {
            return true;
        }
    };

    static boolean isLevelAtLeast(ValueInput input, int level) {
        return input.getIntOr("Bukkit.updateLevel", 2) >= level;
    }

    public CraftEntity getBukkitEntity() {
        if (this.bukkitEntity == null) {
            synchronized (this) {
                if (this.bukkitEntity == null) {
                    return this.bukkitEntity = CraftEntity.getEntity(this.level.getCraftServer(), this);
                }
            }
        }

        return this.bukkitEntity;
    }

    public @Nullable CraftEntity getBukkitEntityRaw() {
        return this.bukkitEntity;
    }

    public void inactiveTick() {
    }

    public final AABB getBoundingBoxAt(double x, double y, double z) {
        return this.dimensions.makeBoundingBox(x, y, z);
    }

    public final boolean moonrise$isHardColliding() {
        return this.isHardColliding;
    }

    public final FullChunkStatus moonrise$getChunkStatus() {
        return this.chunkStatus;
    }

    public final void moonrise$setChunkStatus(FullChunkStatus status) {
        this.chunkStatus = status;
    }

    public final ChunkData moonrise$getChunkData() {
        return this.chunkData;
    }

    public final void moonrise$setChunkData(ChunkData chunkData) {
        this.chunkData = chunkData;
    }

    public final int moonrise$getSectionX() {
        return this.sectionX;
    }

    public final void moonrise$setSectionX(int x) {
        this.sectionX = x;
    }

    public final int moonrise$getSectionY() {
        return this.sectionY;
    }

    public final void moonrise$setSectionY(int y) {
        this.sectionY = y;
    }

    public final int moonrise$getSectionZ() {
        return this.sectionZ;
    }

    public final void moonrise$setSectionZ(int z) {
        this.sectionZ = z;
    }

    public final boolean moonrise$isUpdatingSectionStatus() {
        return this.updatingSectionStatus;
    }

    public final void moonrise$setUpdatingSectionStatus(boolean to) {
        this.updatingSectionStatus = to;
    }

    public final boolean moonrise$hasAnyPlayerPassengers() {
        return this.passengers.isEmpty() ? false : this.getIndirectPassengersStream().anyMatch(entity -> entity instanceof Player);
    }

    private static float[] calculateStepHeights(AABB box, List<VoxelShape> voxels, List<AABB> aabbs, float stepHeight, float collidedY) {
        FloatArraySet ret = new FloatArraySet();
        int i = 0;

        for (int len = voxels.size(); i < len; i++) {
            VoxelShape shape = voxels.get(i);
            double[] yCoords = shape.moonrise$rootCoordinatesY();
            double yOffset = shape.moonrise$offsetY();

            for (double yUnoffset : yCoords) {
                double y = yUnoffset + yOffset;
                float step = (float)(y - box.minY);
                if (step > stepHeight) {
                    break;
                }

                if (!(step < 0.0F) && step != collidedY) {
                    ret.add(step);
                }
            }
        }

        i = 0;

        for (int len = aabbs.size(); i < len; i++) {
            AABB shape = aabbs.get(i);
            float step1 = (float)(shape.minY - box.minY);
            float step2 = (float)(shape.maxY - box.minY);
            if (!(step1 < 0.0F) && step1 != collidedY && !(step1 > stepHeight)) {
                ret.add(step1);
            }

            if (!(step2 < 0.0F) && step2 != collidedY && !(step2 > stepHeight)) {
                ret.add(step2);
            }
        }

        float[] steps = ret.toFloatArray();
        FloatArrays.unstableSort(steps);
        return steps;
    }

    public final ChunkMap.TrackedEntity moonrise$getTrackedEntity() {
        return this.trackedEntity;
    }

    public final void moonrise$setTrackedEntity(ChunkMap.TrackedEntity trackedEntity) {
        this.trackedEntity = trackedEntity;
    }

    private static void collectIndirectPassengers(List<Entity> into, List<Entity> from) {
        for (Entity passenger : from) {
            into.add(passenger);
            collectIndirectPassengers(into, passenger.passengers);
        }
    }

    public Entity(EntityType<?> type, Level level) {
        this.type = type;
        this.level = level;
        this.dimensions = type.getDimensions();
        this.position = Vec3.ZERO;
        this.blockPosition = BlockPos.ZERO;
        this.chunkPosition = ChunkPos.ZERO;
        if (level != null) {
            this.defaultActivationState = ActivationRange.initializeEntityActivationState(this, level.spigotConfig);
        } else {
            this.defaultActivationState = false;
        }

        net.minecraft.network.syncher.SynchedEntityData.Builder builder = new net.minecraft.network.syncher.SynchedEntityData.Builder(this);
        builder.define(DATA_SHARED_FLAGS_ID, (byte)0);
        builder.define(DATA_AIR_SUPPLY_ID, this.getMaxAirSupply());
        builder.define(DATA_CUSTOM_NAME_VISIBLE, false);
        builder.define(DATA_CUSTOM_NAME, Optional.empty());
        builder.define(DATA_SILENT, false);
        builder.define(DATA_NO_GRAVITY, false);
        builder.define(DATA_POSE, Pose.STANDING);
        builder.define(DATA_TICKS_FROZEN, 0);
        this.defineSynchedData(builder);
        this.entityData = builder.build();
        this.setPos(0.0, 0.0, 0.0);
        this.eyeHeight = this.dimensions.eyeHeight();
        this.despawnTime = level != null && type != EntityType.PLAYER
            ? ((Disabled)level.paperConfig().entities.spawning.despawnTime.getOrDefault(type, Disabled.DISABLED)).or(-1)
            : -1;
    }

    public boolean isColliding(BlockPos pos, BlockState state) {
        VoxelShape voxelShape = state.getCollisionShape(this.level(), pos, CollisionContext.of(this)).move(pos);
        return Shapes.joinIsNotEmpty(voxelShape, Shapes.create(this.getBoundingBox()), BooleanOp.AND);
    }

    public int getTeamColor() {
        Team team = this.getTeam();
        return team != null && team.getColor().getColor() != null ? team.getColor().getColor() : 16777215;
    }

    public int getDefaultMaxAirSupply() {
        return 300;
    }

    public boolean isSpectator() {
        return false;
    }

    public boolean canInteractWithLevel() {
        return this.isAlive() && !this.isRemoved() && !this.isSpectator();
    }

    public final void unRide() {
        if (this.isVehicle()) {
            this.ejectPassengers();
        }

        if (this.isPassenger()) {
            this.stopRiding();
        }
    }

    public void syncPacketPositionCodec(double x, double y, double z) {
        this.packetPositionCodec.setBase(new Vec3(x, y, z));
    }

    public VecDeltaCodec getPositionCodec() {
        return this.packetPositionCodec;
    }

    public EntityType<?> getType() {
        return this.type;
    }

    public boolean getRequiresPrecisePosition() {
        return this.requiresPrecisePosition;
    }

    public void setRequiresPrecisePosition(boolean requiresPrecisePosition) {
        this.requiresPrecisePosition = requiresPrecisePosition;
    }

    public int getId() {
        return this.id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public Set<String> getTags() {
        return this.tags;
    }

    public boolean addTag(String tag) {
        return this.tags.add(tag);
    }

    public boolean removeTag(String tag) {
        return this.tags.remove(tag);
    }

    public void kill(ServerLevel level) {
        this.remove(Entity.RemovalReason.KILLED, Cause.DEATH);
        this.gameEvent(GameEvent.ENTITY_DIE);
    }

    public final void discard() {
        this.discard(null);
    }

    public final void discard(@Nullable Cause cause) {
        this.remove(Entity.RemovalReason.DISCARDED, cause);
    }

    protected abstract void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder var1);

    public SynchedEntityData getEntityData() {
        return this.entityData;
    }

    public void refreshEntityData(ServerPlayer to) {
        List<DataValue<?>> list = this.entityData.packAll();
        if (to.getBukkitEntity().canSee(this.getBukkitEntity())) {
            to.connection.send(new ClientboundSetEntityDataPacket(this.getId(), list));
        }
    }

    public void resendPossiblyDesyncedEntityData(ServerPlayer player) {
        if (player.getBukkitEntity().canSee(this.getBukkitEntity())) {
            ServerLevel world = (ServerLevel)this.level();
            ChunkMap.TrackedEntity tracker = world == null ? null : (ChunkMap.TrackedEntity)world.getChunkSource().chunkMap.entityMap.get(this.getId());
            if (tracker == null) {
                return;
            }

            ServerEntity serverEntity = tracker.serverEntity;
            List<Packet<? super ClientGamePacketListener>> list = new ArrayList<>();
            serverEntity.sendPairingData(player, list::add);
            player.connection.send(new ClientboundBundlePacket(list));
        }
    }

    public void resendPossiblyDesyncedDataValues(List<EntityDataAccessor<?>> keys, ServerPlayer to) {
        if (to.getBukkitEntity().canSee(this.getBukkitEntity())) {
            List<DataValue<?>> values = new ArrayList<>(keys.size());

            for (EntityDataAccessor<?> key : keys) {
                DataItem<?> synchedValue = this.entityData.getItem(key);
                values.add(synchedValue.value());
            }

            to.connection.send(new ClientboundSetEntityDataPacket(this.id, values));
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Entity && ((Entity)other).id == this.id;
    }

    @Override
    public int hashCode() {
        return this.id;
    }

    public void remove(Entity.RemovalReason reason) {
        this.remove(reason, null);
    }

    public void remove(Entity.RemovalReason reason, @Nullable Cause eventCause) {
        this.setRemoved(reason, eventCause);
    }

    public void onClientRemoval() {
    }

    public void onRemoval(Entity.RemovalReason reason) {
    }

    public void setPose(Pose pose) {
        if (!this.fixedPose) {
            if (pose != this.getPose()) {
                if (!this.generation) {
                    this.level
                        .getCraftServer()
                        .getPluginManager()
                        .callEvent(new EntityPoseChangeEvent(this.getBukkitEntity(), org.bukkit.entity.Pose.values()[pose.ordinal()]));
                }

                this.entityData.set(DATA_POSE, pose);
            }
        }
    }

    public Pose getPose() {
        return (Pose)this.entityData.get(DATA_POSE);
    }

    public boolean hasPose(Pose pose) {
        return this.getPose() == pose;
    }

    public boolean closerThan(Entity entity, double distance) {
        return this.position().closerThan(entity.position(), distance);
    }

    public boolean closerThan(Entity entity, double horizontalDistance, double verticalDistance) {
        double d = entity.getX() - this.getX();
        double d1 = entity.getY() - this.getY();
        double d2 = entity.getZ() - this.getZ();
        return Mth.lengthSquared(d, d2) < Mth.square(horizontalDistance) && Mth.square(d1) < Mth.square(verticalDistance);
    }

    public void setRot(float yRot, float xRot) {
        if (Float.isNaN(yRot)) {
            yRot = 0.0F;
        }

        if (yRot == Float.POSITIVE_INFINITY || yRot == Float.NEGATIVE_INFINITY) {
            if (this instanceof ServerPlayer) {
                this.level.getCraftServer().getLogger().warning(this.getScoreboardName() + " was caught trying to crash the server with an invalid yaw");
                ((CraftPlayer)this.getBukkitEntity()).kickPlayer("Infinite yaw (Hacking?)");
            }

            yRot = 0.0F;
        }

        if (Float.isNaN(xRot)) {
            xRot = 0.0F;
        }

        if (xRot == Float.POSITIVE_INFINITY || xRot == Float.NEGATIVE_INFINITY) {
            if (this instanceof ServerPlayer) {
                this.level.getCraftServer().getLogger().warning(this.getScoreboardName() + " was caught trying to crash the server with an invalid pitch");
                ((CraftPlayer)this.getBukkitEntity()).kickPlayer("Infinite pitch (Hacking?)");
            }

            xRot = 0.0F;
        }

        this.setYRot(yRot % 360.0F);
        this.setXRot(xRot % 360.0F);
    }

    public final void setPos(Vec3 pos) {
        this.setPos(pos.x(), pos.y(), pos.z());
    }

    public void setPos(double x, double y, double z) {
        this.setPosRaw(x, y, z, true);
    }

    protected final AABB makeBoundingBox() {
        return this.makeBoundingBox(this.position);
    }

    protected AABB makeBoundingBox(Vec3 position) {
        return this.dimensions.makeBoundingBox(position);
    }

    protected void reapplyPosition() {
        this.lastKnownPosition = null;
        this.setPos(this.position.x, this.position.y, this.position.z);
    }

    public void turn(double yRot, double xRot) {
        float f = (float)xRot * 0.15F;
        float f1 = (float)yRot * 0.15F;
        this.setXRot(this.getXRot() + f);
        this.setYRot(this.getYRot() + f1);
        this.setXRot(Mth.clamp(this.getXRot(), -90.0F, 90.0F));
        this.xRotO += f;
        this.yRotO += f1;
        this.xRotO = Mth.clamp(this.xRotO, -90.0F, 90.0F);
        if (this.vehicle != null) {
            this.vehicle.onPassengerTurned(this);
        }
    }

    public void updateDataBeforeSync() {
    }

    public void tick() {
        if (this.despawnTime >= 0 && this.totalEntityAge >= this.despawnTime) {
            this.discard(Cause.DESPAWN);
        } else {
            this.baseTick();
        }
    }

    public void postTick() {
        if (!(this instanceof ServerPlayer) && this.isAlive()) {
            this.handlePortal();
        }
    }

    public void baseTick() {
        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("entityBaseTick");
        if (this.firstTick && this instanceof NeutralMob neutralMob) {
            neutralMob.tickInitialPersistentAnger(this.level);
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            String ulyxEntityTypeName = BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()).getPath();
            if (UlyxConfig.isLoadChunksEntity(ulyxEntityTypeName)) {
                serverLevel.getChunkSource().addTicketWithRadius(TicketType.UNKNOWN, this.chunkPosition(), 1);
            }
        }

        this.computeSpeed();
        this.inBlockState = null;
        if (this.isPassenger() && this.getVehicle().isRemoved()) {
            this.stopRiding();
        }

        if (this.boardingCooldown > 0) {
            this.boardingCooldown--;
        }

        if (this instanceof ServerPlayer) {
            this.handlePortal();
        }

        if (this.canSpawnSprintParticle() && !UlyxConfig.isParticlesDisableSprintParticles()) {
            this.spawnSprintParticle();
        }

        this.wasInPowderSnow = this.isInPowderSnow;
        this.isInPowderSnow = false;
        boolean dryBody = this instanceof Mob && !this.firstTick && !this.wasTouchingWater && !this.isPassenger()
            && this.betweenFluidChecks(UlyxConfig.getPerformanceTickingEntityTicksBetweenWaterChecks()) && this.hasDryBody();
        if (dryBody) {
            this.fluidHeight.clear();
            this.fluidHeight.put(FluidTags.WATER, 0.0);
            this.fluidHeight.put(FluidTags.LAVA, 0.0);
        } else {
            this.updateInWaterStateAndDoFluidPushing();
        }
        this.updateFluidOnEyes(dryBody);
        this.updateSwimming();
        if (this.level() instanceof ServerLevel serverLevelx) {
            if (this.remainingFireTicks > 0) {
                if (this.fireImmune()) {
                    this.clearFire();
                } else {
                    if (this.remainingFireTicks % 20 == 0 && !this.isInLava()) {
                        this.hurtServer(serverLevelx, this.damageSources().onFire(), 1.0F);
                    }

                    this.setRemainingFireTicks(this.remainingFireTicks - 1);
                }
            }
        } else {
            this.clearFire();
        }

        if (this.isInLava()) {
            this.fallDistance *= 0.5;
        } else {
            this.lastLavaContact = null;
        }

        this.checkBelowWorld();
        if (!this.level().isClientSide()) {
            this.setSharedFlagOnFire(this.remainingFireTicks > 0);
        }

        this.firstTick = false;
        if (this.level() instanceof ServerLevel serverLevelxx && this instanceof Leashable) {
            Leashable.tickLeash(serverLevelxx, (Entity & Leashable)this);
        }

        profilerFiller.pop();
    }

    protected void computeSpeed() {
        if (this.lastKnownPosition == null) {
            this.lastKnownPosition = this.position();
        }

        this.lastKnownSpeed = this.position().subtract(this.lastKnownPosition);
        this.lastKnownPosition = this.position();
    }

    public void setSharedFlagOnFire(boolean isOnFire) {
        this.setSharedFlag(0, this.visualFire.toBooleanOrElse(isOnFire));
    }

    public void checkBelowWorld() {
        if (this.level.getWorld().isVoidDamageEnabled()) {
            if (this.getY() < this.level.getMinY() + this.level.getWorld().getVoidDamageMinBuildHeightOffset()
                || this.level.getWorld().getEnvironment() == Environment.NETHER
                    && this.level.paperConfig().environment.netherCeilingVoidDamageHeight.test(v -> this.getY() >= v)
                    && !(this instanceof Player player && player.getAbilities().invulnerable)) {
                this.onBelowWorld();
            }
        }
    }

    public void setPortalCooldown() {
        this.portalCooldown = this.getDimensionChangingDelay();
    }

    public void setPortalCooldown(int portalCooldown) {
        this.portalCooldown = portalCooldown;
    }

    public int getPortalCooldown() {
        return this.portalCooldown;
    }

    public boolean isOnPortalCooldown() {
        return this.portalCooldown > 0;
    }

    protected void processPortalCooldown() {
        if (this.isOnPortalCooldown()) {
            this.portalCooldown--;
        }
    }

    public void lavaIgnite() {
        this.lavaIgnite(this.lastLavaContact);
    }

    public void lavaIgnite(@Nullable BlockPos pos) {
        if (!this.fireImmune()) {
            if (this instanceof LivingEntity && this.remainingFireTicks <= 0) {
                Block damager = pos == null ? null : CraftBlock.at(this.level, pos);
                org.bukkit.entity.Entity damagee = this.getBukkitEntity();
                EntityCombustEvent combustEvent = new EntityCombustByBlockEvent(damager, damagee, 15.0F);
                if (combustEvent.callEvent()) {
                    this.igniteForSeconds(combustEvent.getDuration(), false);
                }
            } else {
                this.igniteForSeconds(15.0F, false);
            }
        }
    }

    public void lavaHurt() {
        this.lavaHurt(this.lastLavaContact);
    }

    public void lavaHurt(@Nullable BlockPos pos) {
        if (!this.fireImmune()
            && this.level() instanceof ServerLevel serverLevel
            && this.hurtServer(serverLevel, this.damageSources().lava().eventBlockDamager(this.level, pos), 4.0F)
            && this.shouldPlayLavaHurtSound()
            && !this.isSilent()) {
            serverLevel.playSound(
                null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_BURN, this.getSoundSource(), 0.4F, 2.0F + this.random.nextFloat() * 0.4F
            );
        }
    }

    protected boolean shouldPlayLavaHurtSound() {
        return true;
    }

    public final void igniteForSeconds(float seconds) {
        this.igniteForSeconds(seconds, true);
    }

    public final void igniteForSeconds(float seconds, boolean callEvent) {
        if (callEvent) {
            EntityCombustEvent event = new EntityCombustEvent(this.getBukkitEntity(), seconds);
            if (!event.callEvent()) {
                return;
            }

            seconds = event.getDuration();
        }

        this.igniteForTicks(Mth.floor(seconds * 20.0F));
    }

    public void igniteForTicks(int ticks) {
        if (this.remainingFireTicks < ticks) {
            this.setRemainingFireTicks(ticks);
        }

        this.clearFreeze();
    }

    public void setRemainingFireTicks(int remainingFireTicks) {
        this.remainingFireTicks = remainingFireTicks;
    }

    public int getRemainingFireTicks() {
        return this.remainingFireTicks;
    }

    public void clearFire() {
        this.setRemainingFireTicks(Math.min(0, this.getRemainingFireTicks()));
    }

    protected void onBelowWorld() {
        this.discard(Cause.OUT_OF_WORLD);
    }

    public boolean isFree(double x, double y, double z) {
        return this.isFree(this.getBoundingBox().move(x, y, z));
    }

    private boolean isFree(AABB box) {
        return this.level().noCollision(this, box) && !this.level().containsAnyLiquid(box);
    }

    public void setOnGround(boolean onGround) {
        this.onGround = onGround;
        this.checkSupportingBlock(onGround, null);
    }

    public void setOnGroundWithMovement(boolean onGround, Vec3 movement) {
        this.setOnGroundWithMovement(onGround, this.horizontalCollision, movement);
    }

    public void setOnGroundWithMovement(boolean onGround, boolean horizontalCollision, Vec3 movement) {
        this.onGround = onGround;
        this.horizontalCollision = horizontalCollision;
        this.checkSupportingBlock(onGround, movement);
    }

    public boolean isSupportedBy(BlockPos pos) {
        return this.mainSupportingBlockPos.isPresent() && this.mainSupportingBlockPos.get().equals(pos);
    }

    protected void checkSupportingBlock(boolean onGround, @Nullable Vec3 movement) {
        if (onGround) {
            AABB boundingBox = this.getBoundingBox();
            AABB aabb = new AABB(boundingBox.minX, boundingBox.minY - 1.0E-6, boundingBox.minZ, boundingBox.maxX, boundingBox.minY, boundingBox.maxZ);
            Optional<BlockPos> optional = this.level.findSupportingBlock(this, aabb);
            if (optional.isPresent() || this.onGroundNoBlocks) {
                this.mainSupportingBlockPos = optional;
            } else if (movement != null) {
                AABB aabb1 = aabb.move(-movement.x, 0.0, -movement.z);
                optional = this.level.findSupportingBlock(this, aabb1);
                this.mainSupportingBlockPos = optional;
            }

            this.onGroundNoBlocks = optional.isEmpty();
        } else {
            this.onGroundNoBlocks = false;
            if (this.mainSupportingBlockPos.isPresent()) {
                this.mainSupportingBlockPos = Optional.empty();
            }
        }
    }

    public boolean onGround() {
        return this.onGround;
    }

    public void move(MoverType type, Vec3 movement) {
        Vec3 originalMovement = movement;
        TickThread.ensureTickThread("Cannot move an entity off-main");
        synchronized (this.posLock) {
            this.moveStartX = this.getX();
            this.moveStartY = this.getY();
            this.moveStartZ = this.getZ();
            this.moveVector = movement;
        }

        try {
            if (this.noPhysics) {
                this.setPos(this.getX() + movement.x, this.getY() + movement.y, this.getZ() + movement.z);
                this.horizontalCollision = false;
                this.verticalCollision = false;
                this.verticalCollisionBelow = false;
                this.minorHorizontalCollision = false;
                return;
            }

            if (type == MoverType.PISTON) {
                this.activatedTick = Math.max(this.activatedTick, (long)(MinecraftServer.currentTick + 20));
                this.activatedImmunityTick = Math.max(this.activatedImmunityTick, (long)(MinecraftServer.currentTick + 20));
                movement = this.limitPistonMovement(movement);
                if (movement.equals(Vec3.ZERO)) {
                    return;
                }
            }

            ProfilerFiller profilerFiller = Profiler.get();
            profilerFiller.push("move");
            if (this.stuckSpeedMultiplier.lengthSqr() > 1.0E-7) {
                if (type != MoverType.PISTON) {
                    movement = movement.multiply(this.stuckSpeedMultiplier);
                }

                this.stuckSpeedMultiplier = Vec3.ZERO;
                this.setDeltaMovement(Vec3.ZERO);
            }

            if (!this.isTemporarilyActive || this instanceof ItemEntity || movement != this.getDeltaMovement() || type != MoverType.SELF) {
                movement = this.maybeBackOffFromEdge(movement, type);
                Vec3 vec3 = this.collide(movement);
                double d = vec3.lengthSqr();
                if (d > 1.0E-7 || movement.lengthSqr() - d < 1.0E-7) {
                    if (this.fallDistance != 0.0 && d >= 1.0) {
                        double min = Math.min(vec3.length(), 8.0);
                        Vec3 vec31 = this.position().add(vec3.normalize().scale(min));
                        BlockHitResult blockHitResult = this.level()
                            .clip(
                                new ClipContext(
                                    this.position(),
                                    vec31,
                                    net.minecraft.world.level.ClipContext.Block.FALLDAMAGE_RESETTING,
                                    net.minecraft.world.level.ClipContext.Fluid.WATER,
                                    this
                                )
                            );
                        if (blockHitResult.getType() != Type.MISS) {
                            this.resetFallDistance();
                        }
                    }

                    Vec3 vec32 = this.position();
                    Vec3 vec33 = vec32.add(vec3);
                    this.addMovementThisTick(new Entity.Movement(vec32, vec33, movement));
                    this.setPos(vec33);
                }

                profilerFiller.pop();
                profilerFiller.push("rest");
                boolean flag = !Mth.equal(movement.x, vec3.x);
                boolean flag1 = !Mth.equal(movement.z, vec3.z);
                this.horizontalCollision = flag || flag1;
                if (Math.abs(movement.y) > 0.0 || this.isLocalInstanceAuthoritative()) {
                    this.verticalCollision = movement.y != vec3.y;
                    this.verticalCollisionBelow = this.verticalCollision && movement.y < 0.0;
                    this.setOnGroundWithMovement(this.verticalCollisionBelow, this.horizontalCollision, vec3);
                }

                if (this.horizontalCollision) {
                    this.minorHorizontalCollision = this.isHorizontalCollisionMinor(vec3);
                } else {
                    this.minorHorizontalCollision = false;
                }

                BlockPos onPosLegacy = this.getOnPosLegacy();
                BlockState blockState = this.level().getBlockState(onPosLegacy);
                if (this.isLocalInstanceAuthoritative()) {
                    this.checkFallDamage(vec3.y, this.onGround(), blockState, onPosLegacy);
                }

                if (this.isRemoved()) {
                    profilerFiller.pop();
                } else {
                    if (this.horizontalCollision) {
                        Vec3 deltaMovement = this.getDeltaMovement();
                        this.setDeltaMovement(flag ? 0.0 : deltaMovement.x, deltaMovement.y, flag1 ? 0.0 : deltaMovement.z);
                    }

                    if (this.canSimulateMovement()) {
                        net.minecraft.world.level.block.Block block = blockState.getBlock();
                        if (movement.y != vec3.y) {
                            block.updateEntityMovementAfterFallOn(this.level(), this);
                        }
                    }

                    if (this.horizontalCollision && this.getBukkitEntity() instanceof Vehicle) {
                        Vehicle vehicle = (Vehicle)this.getBukkitEntity();
                        Block block = this.level.getWorld().getBlockAt(Mth.floor(this.getX()), Mth.floor(this.getY()), Mth.floor(this.getZ()));
                        if (movement.x > vec3.x) {
                            block = block.getRelative(BlockFace.EAST);
                        } else if (movement.x < vec3.x) {
                            block = block.getRelative(BlockFace.WEST);
                        } else if (movement.z > vec3.z) {
                            block = block.getRelative(BlockFace.SOUTH);
                        } else if (movement.z < vec3.z) {
                            block = block.getRelative(BlockFace.NORTH);
                        }

                        if (!block.getType().isAir()) {
                            VehicleBlockCollisionEvent event = new VehicleBlockCollisionEvent(vehicle, block, CraftVector.toBukkit(originalMovement));
                            event.callEvent();
                        }
                    }

                    if (!this.level().isClientSide() || this.isLocalInstanceAuthoritative()) {
                        Entity.MovementEmission movementEmission = this.getMovementEmission();
                        if (movementEmission.emitsAnything() && !this.isPassenger()) {
                            this.applyMovementEmissionAndPlaySound(movementEmission, vec3, onPosLegacy, blockState);
                        }
                    }

                    float blockSpeedFactor = this.getBlockSpeedFactor();
                    this.setDeltaMovement(this.getDeltaMovement().multiply(blockSpeedFactor, 1.0, blockSpeedFactor));
                    profilerFiller.pop();
                }

                return;
            }

            this.setDeltaMovement(Vec3.ZERO);
            profilerFiller.pop();
        } finally {
            synchronized (this.posLock) {
                this.moveVector = null;
            }
        }
    }

    private void applyMovementEmissionAndPlaySound(Entity.MovementEmission movementEmission, Vec3 movement, BlockPos pos, BlockState state) {
        float f = 0.6F;
        float f1 = (float)(movement.length() * 0.6F);
        float f2 = (float)(movement.horizontalDistance() * 0.6F);
        BlockPos onPos = this.getOnPos();
        BlockState blockState = this.level().getBlockState(onPos);
        boolean isStateClimbable = this.isStateClimbable(blockState);
        this.moveDist += isStateClimbable ? f1 : f2;
        this.flyDist += f1;
        if (this.moveDist > this.nextStep && !blockState.isAir()) {
            boolean flag = onPos.equals(pos);
            boolean flag1 = this.vibrationAndSoundEffectsFromBlock(pos, state, movementEmission.emitsSounds(), flag, movement);
            if (!flag) {
                flag1 |= this.vibrationAndSoundEffectsFromBlock(onPos, blockState, false, movementEmission.emitsEvents(), movement);
            }

            if (flag1) {
                this.nextStep = this.nextStep();
            } else if (this.isInWater()) {
                this.nextStep = this.nextStep();
                if (movementEmission.emitsSounds()) {
                    this.waterSwimSound();
                }

                if (movementEmission.emitsEvents()) {
                    this.gameEvent(GameEvent.SWIM);
                }
            }
        } else if (blockState.isAir()) {
            this.processFlappingMovement();
        }
    }

    protected void applyEffectsFromBlocks() {
        this.finalMovementsThisTick.clear();
        this.finalMovementsThisTick.addAll(this.movementThisTick);
        this.movementThisTick.clear();
        if (this.finalMovementsThisTick.isEmpty()) {
            this.finalMovementsThisTick.add(new Entity.Movement(this.oldPosition(), this.position()));
        } else if (this.finalMovementsThisTick.getLast().to.distanceToSqr(this.position()) > 9.9999994E-11F) {
            this.finalMovementsThisTick.add(new Entity.Movement(this.finalMovementsThisTick.getLast().to, this.position()));
        }

        this.applyEffectsFromBlocks(this.finalMovementsThisTick);
    }

    private void addMovementThisTick(Entity.Movement movement) {
        if (this.movementThisTick.size() >= 100) {
            Entity.Movement movement1 = this.movementThisTick.removeFirst();
            Entity.Movement movement2 = this.movementThisTick.removeFirst();
            Entity.Movement movement3 = new Entity.Movement(movement1.from(), movement2.to());
            this.movementThisTick.addFirst(movement3);
        }

        this.movementThisTick.add(movement);
    }

    public void removeLatestMovementRecording() {
        if (!this.movementThisTick.isEmpty()) {
            this.movementThisTick.removeLast();
        }
    }

    protected void clearMovementThisTick() {
        this.movementThisTick.clear();
    }

    public boolean hasMovedHorizontallyRecently() {
        return Math.abs(this.lastKnownSpeed.horizontalDistance()) > 1.0E-5F;
    }

    public void applyEffectsFromBlocks(Vec3 oldPosition, Vec3 position) {
        this.applyEffectsFromBlocks(List.of(new Entity.Movement(oldPosition, position)));
    }

    private void applyEffectsFromBlocks(List<Entity.Movement> movements) {
        if (this.isAffectedByBlocks()) {
            if (this.onGround()) {
                BlockPos onPosLegacy = this.getOnPosLegacy();
                BlockState blockState = this.level().getBlockState(onPosLegacy);
                blockState.getBlock().stepOn(this.level(), onPosLegacy, blockState, this);
            }

            boolean isOnFire = this.isOnFire();
            boolean isFreezing = this.isFreezing();
            int remainingFireTicks = this.getRemainingFireTicks();
            this.checkInsideBlocks(movements, this.insideEffectCollector);
            this.insideEffectCollector.applyAndClear(this);
            if (this.isInRain()) {
                this.clearFire();
            }

            if (isOnFire && !this.isOnFire() || isFreezing && !this.isFreezing()) {
                this.playEntityOnFireExtinguishedSound();
            }

            boolean flag = this.getRemainingFireTicks() > remainingFireTicks;
            if (!this.level().isClientSide() && !this.isOnFire() && !flag) {
                this.setRemainingFireTicks(-this.getFireImmuneTicks());
            }
        }
    }

    public boolean isAffectedByBlocks() {
        return !this.isRemoved() && !this.noPhysics;
    }

    private boolean isStateClimbable(BlockState state) {
        return state.is(BlockTags.CLIMBABLE) || state.is(Blocks.POWDER_SNOW);
    }

    private boolean vibrationAndSoundEffectsFromBlock(BlockPos pos, BlockState state, boolean playStepSound, boolean broadcastGameEvent, Vec3 entityPos) {
        if (state.isAir()) {
            return false;
        } else {
            boolean isStateClimbable = this.isStateClimbable(state);
            if ((this.onGround() || isStateClimbable || this.isCrouching() && entityPos.y == 0.0 || this.isOnRails()) && !this.isSwimming()) {
                if (playStepSound) {
                    this.walkingStepSound(pos, state);
                }

                if (broadcastGameEvent) {
                    this.level().gameEvent(GameEvent.STEP, this.position(), Context.of(this, state));
                }

                return true;
            } else {
                return false;
            }
        }
    }

    protected boolean isHorizontalCollisionMinor(Vec3 deltaMovement) {
        return false;
    }

    protected void playEntityOnFireExtinguishedSound() {
        if (!this.level.isClientSide()) {
            this.level()
                .playSound(
                    null,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    SoundEvents.GENERIC_EXTINGUISH_FIRE,
                    this.getSoundSource(),
                    0.7F,
                    1.6F + (this.random.nextFloat() - this.random.nextFloat()) * 0.4F
                );
        }
    }

    public void extinguishFire() {
        if (this.isOnFire()) {
            this.playEntityOnFireExtinguishedSound();
        }

        this.clearFire();
    }

    protected void processFlappingMovement() {
        if (this.isFlapping()) {
            this.onFlap();
            if (this.getMovementEmission().emitsEvents()) {
                this.gameEvent(GameEvent.FLAP);
            }
        }
    }

    @Deprecated
    public BlockPos getOnPosLegacy() {
        return this.getOnPos(0.2F);
    }

    public BlockPos getBlockPosBelowThatAffectsMyMovement() {
        return this.getOnPos(0.500001F);
    }

    public BlockPos getOnPos() {
        return this.getOnPos(1.0E-5F);
    }

    protected BlockPos getOnPos(float yOffset) {
        if (this.mainSupportingBlockPos.isPresent() && this.level().getChunkIfLoadedImmediately(this.mainSupportingBlockPos.get()) != null) {
            BlockPos blockPos = this.mainSupportingBlockPos.get();
            if (!(yOffset > 1.0E-5F)) {
                return blockPos;
            } else {
                BlockState blockState = this.level().getBlockState(blockPos);
                return (!(yOffset <= 0.5) || !blockState.is(BlockTags.FENCES))
                        && !blockState.is(BlockTags.WALLS)
                        && !(blockState.getBlock() instanceof FenceGateBlock)
                    ? blockPos.atY(Mth.floor(this.position.y - yOffset))
                    : blockPos;
            }
        } else {
            int floor = Mth.floor(this.position.x);
            int floor1 = Mth.floor(this.position.y - yOffset);
            int floor2 = Mth.floor(this.position.z);
            return new BlockPos(floor, floor1, floor2);
        }
    }

    protected float getBlockJumpFactor() {
        float jumpFactor = this.level().getBlockState(this.blockPosition()).getBlock().getJumpFactor();
        float jumpFactor1 = this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).getBlock().getJumpFactor();
        return jumpFactor == 1.0 ? jumpFactor1 : jumpFactor;
    }

    protected float getBlockSpeedFactor() {
        BlockState blockState = this.level().getBlockState(this.blockPosition());
        float speedFactor = blockState.getBlock().getSpeedFactor();
        if (!blockState.is(Blocks.WATER) && !blockState.is(Blocks.BUBBLE_COLUMN)) {
            return speedFactor == 1.0 ? this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).getBlock().getSpeedFactor() : speedFactor;
        } else {
            return speedFactor;
        }
    }

    protected Vec3 maybeBackOffFromEdge(Vec3 movement, MoverType type) {
        return movement;
    }

    protected Vec3 limitPistonMovement(Vec3 pos) {
        if (pos.lengthSqr() <= 1.0E-7) {
            return pos;
        } else {
            long gameTime = this.level().getGameTime();
            if (gameTime != this.pistonDeltasGameTime) {
                Arrays.fill(this.pistonDeltas, 0.0);
                this.pistonDeltasGameTime = gameTime;
            }

            if (pos.x != 0.0) {
                double d = this.applyPistonMovementRestriction(Axis.X, pos.x);
                return Math.abs(d) <= 1.0E-5F ? Vec3.ZERO : new Vec3(d, 0.0, 0.0);
            } else if (pos.y != 0.0) {
                double d = this.applyPistonMovementRestriction(Axis.Y, pos.y);
                return Math.abs(d) <= 1.0E-5F ? Vec3.ZERO : new Vec3(0.0, d, 0.0);
            } else if (pos.z != 0.0) {
                double d = this.applyPistonMovementRestriction(Axis.Z, pos.z);
                return Math.abs(d) <= 1.0E-5F ? Vec3.ZERO : new Vec3(0.0, 0.0, d);
            } else {
                return Vec3.ZERO;
            }
        }
    }

    private double applyPistonMovementRestriction(Axis axis, double distance) {
        int ordinal = axis.ordinal();
        double d = Mth.clamp(distance + this.pistonDeltas[ordinal], -0.51, 0.51);
        distance = d - this.pistonDeltas[ordinal];
        this.pistonDeltas[ordinal] = d;
        return distance;
    }

    public double getAvailableSpaceBelow(double distance) {
        AABB boundingBox = this.getBoundingBox();
        AABB aabb = boundingBox.setMinY(boundingBox.minY - distance).setMaxY(boundingBox.minY);
        List<VoxelShape> list = collectAllColliders(this, this.level, aabb);
        return list.isEmpty() ? distance : -Shapes.collide(Axis.Y, boundingBox, list, -distance);
    }

    private Vec3 collide(Vec3 movement) {
        boolean xZero = movement.x == 0.0;
        boolean yZero = movement.y == 0.0;
        boolean zZero = movement.z == 0.0;
        if (xZero & yZero & zZero) {
            return movement;
        } else {
            AABB currentBox = this.getBoundingBox();
            List<VoxelShape> potentialCollisionsVoxel = new ArrayList<>();
            List<AABB> potentialCollisionsBB = new ArrayList<>();
            AABB initialCollisionBox;
            if (xZero & zZero) {
                initialCollisionBox = movement.y < 0.0 ? CollisionUtil.cutDownwards(currentBox, movement.y) : CollisionUtil.cutUpwards(currentBox, movement.y);
            } else {
                initialCollisionBox = currentBox.expandTowards(movement);
            }

            List<AABB> entityAABBs = new ArrayList<>();
            CollisionUtil.getEntityHardCollisions(this.level, this, initialCollisionBox, entityAABBs, 0, null);
            CollisionUtil.getCollisionsForBlocksOrWorldBorder(this.level, this, initialCollisionBox, potentialCollisionsVoxel, potentialCollisionsBB, 4, null);
            potentialCollisionsBB.addAll(entityAABBs);
            Vec3 collided = CollisionUtil.performCollisions(movement, currentBox, potentialCollisionsVoxel, potentialCollisionsBB);
            boolean collidedX = collided.x != movement.x;
            boolean collidedY = collided.y != movement.y;
            boolean collidedZ = collided.z != movement.z;
            boolean collidedDownwards = collidedY && movement.y < 0.0;
            double stepHeight;
            if ((collidedDownwards || this.onGround) && (collidedX || collidedZ) && !((stepHeight = this.maxUpStep()) <= 0.0)) {
                AABB collidedYBox = collidedDownwards ? currentBox.move(0.0, collided.y, 0.0) : currentBox;
                AABB stepRetrievalBox = collidedYBox.expandTowards(movement.x, stepHeight, movement.z);
                if (!collidedDownwards) {
                    stepRetrievalBox = stepRetrievalBox.expandTowards(0.0, -1.0E-5F, 0.0);
                }

                List<VoxelShape> stepVoxels = new ArrayList<>();
                List<AABB> stepAABBs = entityAABBs;
                CollisionUtil.getCollisionsForBlocksOrWorldBorder(this.level, this, stepRetrievalBox, stepVoxels, entityAABBs, 4, null);

                for (float step : calculateStepHeights(collidedYBox, stepVoxels, entityAABBs, (float)stepHeight, (float)collided.y)) {
                    Vec3 stepResult = CollisionUtil.performCollisions(new Vec3(movement.x, step, movement.z), collidedYBox, stepVoxels, stepAABBs);
                    if (stepResult.horizontalDistanceSqr() > collided.horizontalDistanceSqr()) {
                        return stepResult.add(0.0, collidedYBox.minY - currentBox.minY, 0.0);
                    }
                }

                return collided;
            } else {
                return collided;
            }
        }
    }

    private static float[] collectCandidateStepUpHeights(AABB box, List<VoxelShape> colliders, float deltaY, float maxUpStep) {
        FloatSet set = new FloatArraySet(4);

        for (VoxelShape voxelShape : colliders) {
            DoubleListIterator var7 = voxelShape.getCoords(Axis.Y).iterator();

            while (var7.hasNext()) {
                double d = (Double)var7.next();
                float f = (float)(d - box.minY);
                if (!(f < 0.0F) && f != maxUpStep) {
                    if (f > deltaY) {
                        break;
                    }

                    set.add(f);
                }
            }
        }

        float[] floats = set.toFloatArray();
        FloatArrays.unstableSort(floats);
        return floats;
    }

    public static Vec3 collideBoundingBox(@Nullable Entity entity, Vec3 vec, AABB collisionBox, Level level, List<VoxelShape> potentialHits) {
        List<VoxelShape> list = collectColliders(entity, level, potentialHits, collisionBox.expandTowards(vec));
        return collideWithShapes(vec, collisionBox, list);
    }

    public static List<VoxelShape> collectAllColliders(@Nullable Entity entity, Level level, AABB boundingBox) {
        List<VoxelShape> entityCollisions = level.getEntityCollisions(entity, boundingBox);
        return collectColliders(entity, level, entityCollisions, boundingBox);
    }

    private static List<VoxelShape> collectColliders(@Nullable Entity entity, Level level, List<VoxelShape> collisions, AABB boundingBox) {
        Builder<VoxelShape> builder = ImmutableList.builderWithExpectedSize(collisions.size() + 1);
        if (!collisions.isEmpty()) {
            builder.addAll(collisions);
        }

        WorldBorder worldBorder = level.getWorldBorder();
        boolean flag = entity != null && worldBorder.isInsideCloseToBorder(entity, boundingBox);
        if (flag) {
            builder.add(worldBorder.getCollisionShape());
        }

        builder.addAll(level.getBlockCollisions(entity, boundingBox));
        return builder.build();
    }

    private static Vec3 collideWithShapes(Vec3 deltaMovement, AABB entityBB, List<VoxelShape> shapes) {
        if (shapes.isEmpty()) {
            return deltaMovement;
        } else {
            Vec3 vec3 = Vec3.ZERO;
            UnmodifiableIterator var4 = Direction.axisStepOrder(deltaMovement).iterator();

            while (var4.hasNext()) {
                Axis axis = (Axis)var4.next();
                double d = deltaMovement.get(axis);
                if (d != 0.0) {
                    double d1 = Shapes.collide(axis, entityBB.move(vec3), shapes, d);
                    vec3 = vec3.with(axis, d1);
                }
            }

            return vec3;
        }
    }

    protected float nextStep() {
        return (int)this.moveDist + 1;
    }

    public SoundEvent getSwimSound() {
        return SoundEvents.GENERIC_SWIM;
    }

    public SoundEvent getSwimSplashSound() {
        return SoundEvents.GENERIC_SPLASH;
    }

    public SoundEvent getSwimHighSpeedSplashSound() {
        return SoundEvents.GENERIC_SPLASH;
    }

    private void checkInsideBlocks(List<Entity.Movement> movements, StepBasedCollector stepBasedCollector) {
        if (this.isAffectedByBlocks()) {
            LongSet set = this.visitedBlocks;

            for (Entity.Movement movement : movements) {
                Vec3 vec3 = movement.from;
                Vec3 vec31 = movement.to().subtract(movement.from());
                int i = 16;
                if (movement.axisDependentOriginalMovement().isPresent() && vec31.lengthSqr() > 0.0) {
                    UnmodifiableIterator var9 = Direction.axisStepOrder(movement.axisDependentOriginalMovement().get()).iterator();

                    while (var9.hasNext()) {
                        Axis axis = (Axis)var9.next();
                        double d = vec31.get(axis);
                        if (d != 0.0) {
                            Vec3 vec32 = vec3.relative(axis.getPositive(), d);
                            i -= this.checkInsideBlocks(vec3, vec32, stepBasedCollector, set, i);
                            vec3 = vec32;
                        }
                    }
                } else {
                    i -= this.checkInsideBlocks(movement.from(), movement.to(), stepBasedCollector, set, 16);
                }

                if (i <= 0) {
                    this.checkInsideBlocks(movement.to(), movement.to(), stepBasedCollector, set, 1);
                }
            }

            set.clear();
        }
    }

    private int checkInsideBlocks(Vec3 from, Vec3 to, StepBasedCollector stepBasedCollector, LongSet visited, int maxSteps) {
        AABB aabb = this.makeBoundingBox(to).deflate(1.0E-5F);
        boolean flag = from.distanceToSqr(to) > Mth.square(0.9999900000002526);
        boolean flag1 = this.level instanceof ServerLevel serverLevel
            && serverLevel.getServer().debugSubscribers().hasAnySubscriberFor(DebugSubscriptions.ENTITY_BLOCK_INTERSECTIONS);
        AtomicInteger atomicInteger = new AtomicInteger();
        BlockGetter.forEachBlockIntersectedBetween(
            from,
            to,
            aabb,
            (pos, index) -> {
                if (!this.isAlive()) {
                    return false;
                } else if (index >= maxSteps) {
                    return false;
                } else {
                    atomicInteger.set(index);
                    BlockState blockState = this.level().getBlockState(pos);
                    if (blockState.isAir()) {
                        if (flag1) {
                            this.debugBlockIntersection((ServerLevel)this.level(), pos.immutable(), false, false);
                        }

                        return true;
                    } else {
                        VoxelShape entityInsideCollisionShape = blockState.getEntityInsideCollisionShape(this.level(), pos, this);
                        boolean flag2 = entityInsideCollisionShape == Shapes.block()
                            || this.collidedWithShapeMovingFrom(from, to, entityInsideCollisionShape.move(new Vec3(pos)).toAabbs());
                        boolean flag3 = this.collidedWithFluid(blockState.getFluidState(), pos, from, to);
                        if ((flag2 || flag3) && visited.add(pos.asLong())) {
                            if (flag2) {
                                try {
                                    boolean flag4 = flag || aabb.intersects(pos);
                                    stepBasedCollector.advanceStep(index, pos);
                                    blockState.entityInside(this.level(), pos, this, stepBasedCollector, flag4);
                                    this.onInsideBlock(blockState);
                                } catch (Throwable var201) {
                                    CrashReport crashReport = CrashReport.forThrowable(var201, "Colliding entity with block");
                                    CrashReportCategory crashReportCategory = crashReport.addCategory("Block being collided with");
                                    CrashReportCategory.populateBlockDetails(crashReportCategory, this.level(), pos, blockState);
                                    CrashReportCategory crashReportCategory1 = crashReport.addCategory("Entity being checked for collision");
                                    this.fillCrashReportCategory(crashReportCategory1);
                                    throw new ReportedException(crashReport);
                                }
                            }

                            if (flag3) {
                                stepBasedCollector.advanceStep(index, pos);
                                blockState.getFluidState().entityInside(this.level(), pos, this, stepBasedCollector);
                            }

                            if (flag1) {
                                this.debugBlockIntersection((ServerLevel)this.level(), pos.immutable(), flag2, flag3);
                            }

                            return true;
                        } else {
                            return true;
                        }
                    }
                }
            }
        );
        return atomicInteger.get() + 1;
    }

    private void debugBlockIntersection(ServerLevel level, BlockPos pos, boolean inBlock, boolean inFluid) {
        DebugEntityBlockIntersection debugEntityBlockIntersection;
        if (inFluid) {
            debugEntityBlockIntersection = DebugEntityBlockIntersection.IN_FLUID;
        } else if (inBlock) {
            debugEntityBlockIntersection = DebugEntityBlockIntersection.IN_BLOCK;
        } else {
            debugEntityBlockIntersection = DebugEntityBlockIntersection.IN_AIR;
        }

        level.debugSynchronizers().sendBlockValue(pos, DebugSubscriptions.ENTITY_BLOCK_INTERSECTIONS, debugEntityBlockIntersection);
    }

    public boolean collidedWithFluid(FluidState fluid, BlockPos pos, Vec3 from, Vec3 to) {
        AABB aabb = fluid.getAABB(this.level(), pos);
        return aabb != null && this.collidedWithShapeMovingFrom(from, to, List.of(aabb));
    }

    public boolean collidedWithShapeMovingFrom(Vec3 from, Vec3 to, List<AABB> boxes) {
        AABB aabb = this.makeBoundingBox(from);
        Vec3 vec3 = to.subtract(from);
        return aabb.collidedAlongVector(vec3, boxes);
    }

    protected void onInsideBlock(BlockState state) {
    }

    public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) {
        BlockPos blockPos = level.getRespawnData().pos();
        Vec3 center = blockPos.getCenter();
        int i = level.getChunkAt(blockPos).getHeight(Types.MOTION_BLOCKING_NO_LEAVES, blockPos.getX(), blockPos.getZ()) + 1;
        return BlockPos.containing(center.x, i, center.z);
    }

    public void gameEvent(Holder<GameEvent> gameEvent, @Nullable Entity entity) {
        this.level().gameEvent(entity, gameEvent, this.position);
    }

    public void gameEvent(Holder<GameEvent> gameEvent) {
        this.gameEvent(gameEvent, this);
    }

    private void walkingStepSound(BlockPos pos, BlockState state) {
        this.playStepSound(pos, state);
        if (this.shouldPlayAmethystStepSound(state)) {
            this.playAmethystStepSound();
        }
    }

    protected void waterSwimSound() {
        Entity entity = Objects.requireNonNullElse(this.getControllingPassenger(), this);
        float f = entity == this ? 0.35F : 0.4F;
        Vec3 deltaMovement = entity.getDeltaMovement();
        float min = Math.min(
            1.0F, (float)Math.sqrt(deltaMovement.x * deltaMovement.x * 0.2F + deltaMovement.y * deltaMovement.y + deltaMovement.z * deltaMovement.z * 0.2F) * f
        );
        this.playSwimSound(min);
    }

    protected BlockPos getPrimaryStepSoundBlockPos(BlockPos pos) {
        BlockPos blockPos = pos.above();
        BlockState blockState = this.level().getBlockState(blockPos);
        return !blockState.is(BlockTags.INSIDE_STEP_SOUND_BLOCKS) && !blockState.is(BlockTags.COMBINATION_STEP_SOUND_BLOCKS) ? pos : blockPos;
    }

    protected void playCombinationStepSounds(BlockState primaryState, BlockState secondaryState) {
        SoundType soundType = primaryState.getSoundType();
        this.playSound(soundType.getStepSound(), soundType.getVolume() * 0.15F, soundType.getPitch());
        this.playMuffledStepSound(secondaryState);
    }

    protected void playMuffledStepSound(BlockState state) {
        SoundType soundType = state.getSoundType();
        this.playSound(soundType.getStepSound(), soundType.getVolume() * 0.05F, soundType.getPitch() * 0.8F);
    }

    protected void playStepSound(BlockPos pos, BlockState state) {
        SoundType soundType = state.getSoundType();
        this.playSound(soundType.getStepSound(), soundType.getVolume() * 0.15F, soundType.getPitch());
    }

    private boolean shouldPlayAmethystStepSound(BlockState state) {
        return state.is(BlockTags.CRYSTAL_SOUND_BLOCKS) && this.tickCount >= this.lastCrystalSoundPlayTick + 20;
    }

    private void playAmethystStepSound() {
        this.crystalSoundIntensity = this.crystalSoundIntensity * (float)Math.pow(0.997, this.tickCount - this.lastCrystalSoundPlayTick);
        this.crystalSoundIntensity = Math.min(1.0F, this.crystalSoundIntensity + 0.07F);
        float f = 0.5F + this.crystalSoundIntensity * this.random.nextFloat() * 1.2F;
        float f1 = 0.1F + this.crystalSoundIntensity * 1.2F;
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, f1, f);
        this.lastCrystalSoundPlayTick = this.tickCount;
    }

    protected void playSwimSound(float volume) {
        this.playSound(this.getSwimSound(), volume, 1.0F + (this.random.nextFloat() - this.random.nextFloat()) * 0.4F);
    }

    protected void onFlap() {
    }

    protected boolean isFlapping() {
        return false;
    }

    public void playSound(SoundEvent sound, float volume, float pitch) {
        if (!this.isSilent()) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), sound, this.getSoundSource(), volume, pitch);
        }
    }

    public void playSound(SoundEvent sound) {
        if (!this.isSilent()) {
            this.playSound(sound, 1.0F, 1.0F);
        }
    }

    public boolean isSilent() {
        return (Boolean)this.entityData.get(DATA_SILENT);
    }

    public void setSilent(boolean isSilent) {
        this.entityData.set(DATA_SILENT, isSilent);
    }

    public boolean isNoGravity() {
        return (Boolean)this.entityData.get(DATA_NO_GRAVITY);
    }

    public void setNoGravity(boolean noGravity) {
        this.entityData.set(DATA_NO_GRAVITY, noGravity);
    }

    protected double getDefaultGravity() {
        return 0.0;
    }

    public final double getGravity() {
        return this.isNoGravity() ? 0.0 : this.getDefaultGravity();
    }

    protected void applyGravity() {
        double gravity = this.getGravity();
        if (gravity != 0.0) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -gravity, 0.0));
        }
    }

    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.ALL;
    }

    public boolean dampensVibrations() {
        return false;
    }

    public final void doCheckFallDamage(double x, double y, double z, boolean onGround) {
        if (!this.touchingUnloadedChunk()) {
            this.checkSupportingBlock(onGround, new Vec3(x, y, z));
            BlockPos onPosLegacy = this.getOnPosLegacy();
            BlockState blockState = this.level().getBlockState(onPosLegacy);
            this.checkFallDamage(y, onGround, blockState, onPosLegacy);
        }
    }

    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (!this.isInWater() && y < 0.0) {
            this.fallDistance -= (float)y;
        }

        if (onGround) {
            if (this.fallDistance > 0.0) {
                state.getBlock().fallOn(this.level(), state, pos, this, this.fallDistance);
                this.level()
                    .gameEvent(
                        GameEvent.HIT_GROUND,
                        this.position,
                        Context.of(this, this.mainSupportingBlockPos.<BlockState>map(supportingPos -> this.level().getBlockState(supportingPos)).orElse(state))
                    );
            }

            this.resetFallDistance();
        }
    }

    public boolean fireImmune() {
        return this.getType().fireImmune();
    }

    public boolean causeFallDamage(double fallDistance, float damageMultiplier, DamageSource damageSource) {
        if (this.type.is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) {
            return false;
        } else {
            this.propagateFallToPassengers(fallDistance, damageMultiplier, damageSource);
            return false;
        }
    }

    protected void propagateFallToPassengers(double fallDistance, float damageMultiplier, DamageSource damageSource) {
        if (this.isVehicle()) {
            for (Entity entity : this.getPassengers()) {
                entity.causeFallDamage(fallDistance, damageMultiplier, damageSource);
            }
        }
    }

    public boolean isInWater() {
        return this.wasTouchingWater;
    }

    public boolean isInRain() {
        BlockPos blockPos = this.blockPosition();
        return this.level().isRainingAt(blockPos)
            || this.level().isRainingAt(BlockPos.containing(blockPos.getX(), this.getBoundingBox().maxY, blockPos.getZ()));
    }

    public boolean isInWaterOrRain() {
        return this.isInWater() || this.isInRain();
    }

    public boolean isInLiquid() {
        return this.isInWater() || this.isInLava();
    }

    public boolean isUnderWater() {
        return this.wasEyeInWater && this.isInWater();
    }

    public boolean isInShallowWater() {
        return this.isInWater() && !this.isUnderWater();
    }

    public boolean isInClouds() {
        if (ARGB.alpha((Integer)this.level.environmentAttributes().getValue(EnvironmentAttributes.CLOUD_COLOR, this.position())) == 0) {
            return false;
        } else {
            float value = (Float)this.level.environmentAttributes().getValue(EnvironmentAttributes.CLOUD_HEIGHT, this.position());
            if (this.getY() + this.getBbHeight() < value) {
                return false;
            } else {
                float f = value + 4.0F;
                return this.getY() <= f;
            }
        }
    }

    public void updateSwimming() {
        if (this.isSwimming()) {
            this.setSwimming(this.isSprinting() && this.isInWater() && !this.isPassenger());
        } else {
            this.setSwimming(
                this.isSprinting() && this.isUnderWater() && !this.isPassenger() && this.level().getFluidState(this.blockPosition).is(FluidTags.WATER)
            );
        }
    }

    private boolean betweenFluidChecks(int interval) {
        return interval > 1 && ((long)this.tickCount + this.getId()) % interval != 0;
    }

    // A single live scan can rule out both fluids. Never infer dryness from a previous tick:
    // buckets, waterlogging and flowing fluids can change even around a motionless mob.
    private boolean hasDryBody() {
        AABB box = this.getBoundingBox().deflate(0.001);
        return this.isClearVolume(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
            Mth.ceil(box.maxX) - 1, Mth.ceil(box.maxY) - 1, Mth.ceil(box.maxZ) - 1, false);
    }

    // A negative result just selects the normal fluid check or ray trace. Stay in one loaded section.
    final boolean isClearVolume(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean requireAir) {
        if (minX > maxX || minY > maxY || minZ > maxZ || (minX >> 4) != (maxX >> 4)
            || (minY >> 4) != (maxY >> 4) || (minZ >> 4) != (maxZ >> 4)
            || this.level.isOutsideBuildHeight(minY) || this.level.isOutsideBuildHeight(maxY)
            || (!requireAir && this.touchingUnloadedChunk())) {
            return false;
        }
        var chunk = this.level.getChunkIfLoaded(minX >> 4, minZ >> 4);
        if (chunk == null) {
            return false;
        }
        LevelChunkSection section = chunk.getSections()[this.level.getSectionIndex(minY)];
        if (!section.hasOnlyAir()) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    int row = (y & 15) << 8 | (z & 15) << 4;
                    for (int x = minX; x <= maxX; x++) {
                        BlockState state = (BlockState)section.states.get(row | (x & 15));
                        if (requireAir ? !state.isAir() : !state.getFluidState().isEmpty()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    protected boolean updateInWaterStateAndDoFluidPushing() {
        this.fluidHeight.clear();
        this.updateInWaterStateAndDoWaterCurrentPushing();
        double d = this.level.environmentAttributes().getDimensionValue(EnvironmentAttributes.FAST_LAVA) ? 0.007 : 0.0023333333333333335;
        boolean flag = this.updateFluidHeightAndDoFluidPushing(FluidTags.LAVA, d);
        return this.isInWater() || flag;
    }

    void updateInWaterStateAndDoWaterCurrentPushing() {
        if (this.getVehicle() instanceof AbstractBoat abstractBoat && !abstractBoat.isUnderWater()) {
            this.wasTouchingWater = false;
        } else if (this.updateFluidHeightAndDoFluidPushing(FluidTags.WATER, 0.014)) {
            if (!this.wasTouchingWater && !this.firstTick) {
                this.doWaterSplashEffect();
            }

            this.resetFallDistance();
            this.wasTouchingWater = true;
        } else {
            this.wasTouchingWater = false;
        }
    }

    private void updateFluidOnEyes(boolean dryBody) {
        this.wasEyeInWater = this.isEyeInFluid(FluidTags.WATER);
        this.fluidOnEyes.clear();
        double eyeY = this.getEyeY();
        boolean fastEyes = this instanceof Mob && !this.firstTick
            && this.betweenFluidChecks(UlyxConfig.getPerformanceTickingEntityTicksBetweenFluidOnEyes());
        // Only reuse this call's scan when the actual eye point is inside its deflated bounds.
        if (fastEyes && dryBody && this.getBoundingBox().deflate(0.001).contains(this.getX(), eyeY, this.getZ())) {
            return;
        }
        if (!(
            this.getVehicle() instanceof AbstractBoat abstractBoat
                && !abstractBoat.isUnderWater()
                && abstractBoat.getBoundingBox().maxY >= eyeY
                && abstractBoat.getBoundingBox().minY <= eyeY
        )) {
            BlockPos blockPos = fastEyes && Mth.floor(eyeY) == this.getBlockY() ? this.blockPosition
                : BlockPos.containing(this.getX(), eyeY, this.getZ());
            FluidState fluidState = this.level().getFluidState(blockPos);
            if (fastEyes && fluidState.isEmpty()) {
                return;
            }
            double d = blockPos.getY() + fluidState.getHeight(this.level(), blockPos);
            if (d > eyeY) {
                fluidState.getTags().forEach(this.fluidOnEyes::add);
            }
        }
    }

    protected void doWaterSplashEffect() {
        Entity entity = Objects.requireNonNullElse(this.getControllingPassenger(), this);
        float f = entity == this ? 0.2F : 0.9F;
        Vec3 deltaMovement = entity.getDeltaMovement();
        float min = Math.min(
            1.0F, (float)Math.sqrt(deltaMovement.x * deltaMovement.x * 0.2F + deltaMovement.y * deltaMovement.y + deltaMovement.z * deltaMovement.z * 0.2F) * f
        );
        if (min < 0.25F) {
            this.playSound(this.getSwimSplashSound(), min, 1.0F + (this.random.nextFloat() - this.random.nextFloat()) * 0.4F);
        } else {
            this.playSound(this.getSwimHighSpeedSplashSound(), min, 1.0F + (this.random.nextFloat() - this.random.nextFloat()) * 0.4F);
        }

        float f1 = Mth.floor(this.getY());

        for (int i = 0; i < 1.0F + this.dimensions.width() * 20.0F; i++) {
            double d = (this.random.nextDouble() * 2.0 - 1.0) * this.dimensions.width();
            double d1 = (this.random.nextDouble() * 2.0 - 1.0) * this.dimensions.width();
            this.level()
                .addParticle(
                    ParticleTypes.BUBBLE,
                    this.getX() + d,
                    f1 + 1.0F,
                    this.getZ() + d1,
                    deltaMovement.x,
                    deltaMovement.y - this.random.nextDouble() * 0.2F,
                    deltaMovement.z
                );
        }

        for (int i = 0; i < 1.0F + this.dimensions.width() * 20.0F; i++) {
            double d = (this.random.nextDouble() * 2.0 - 1.0) * this.dimensions.width();
            double d1 = (this.random.nextDouble() * 2.0 - 1.0) * this.dimensions.width();
            this.level().addParticle(ParticleTypes.SPLASH, this.getX() + d, f1 + 1.0F, this.getZ() + d1, deltaMovement.x, deltaMovement.y, deltaMovement.z);
        }

        this.gameEvent(GameEvent.SPLASH);
    }

    @Deprecated
    protected BlockState getBlockStateOnLegacy() {
        return this.level().getBlockState(this.getOnPosLegacy());
    }

    public BlockState getBlockStateOn() {
        return this.level().getBlockState(this.getOnPos());
    }

    public boolean canSpawnSprintParticle() {
        return this.isSprinting() && !this.isInWater() && !this.isSpectator() && !this.isCrouching() && !this.isInLava() && this.isAlive();
    }

    protected void spawnSprintParticle() {
        BlockPos onPosLegacy = this.getOnPosLegacy();
        BlockState blockState = this.level().getBlockState(onPosLegacy);
        if (blockState.getRenderShape() != RenderShape.INVISIBLE) {
            Vec3 deltaMovement = this.getDeltaMovement();
            BlockPos blockPos = this.blockPosition();
            double d = this.getX() + (this.random.nextDouble() - 0.5) * this.dimensions.width();
            double d1 = this.getZ() + (this.random.nextDouble() - 0.5) * this.dimensions.width();
            if (blockPos.getX() != onPosLegacy.getX()) {
                d = Mth.clamp(d, onPosLegacy.getX(), onPosLegacy.getX() + 1.0);
            }

            if (blockPos.getZ() != onPosLegacy.getZ()) {
                d1 = Mth.clamp(d1, onPosLegacy.getZ(), onPosLegacy.getZ() + 1.0);
            }

            this.level()
                .addParticle(
                    new BlockParticleOption(ParticleTypes.BLOCK, blockState), d, this.getY() + 0.1, d1, deltaMovement.x * -4.0, 1.5, deltaMovement.z * -4.0
                );
        }
    }

    public boolean isEyeInFluid(TagKey<Fluid> fluidTag) {
        return this.fluidOnEyes.contains(fluidTag);
    }

    public boolean isInLava() {
        return !this.firstTick && this.fluidHeight.getDouble(FluidTags.LAVA) > 0.0;
    }

    public void moveRelative(float amount, Vec3 relative) {
        Vec3 inputVector = getInputVector(relative, amount, this.getYRot());
        this.setDeltaMovement(this.getDeltaMovement().add(inputVector));
    }

    protected static Vec3 getInputVector(Vec3 relative, float motionScaler, float facing) {
        double d = relative.lengthSqr();
        if (d < 1.0E-7) {
            return Vec3.ZERO;
        } else {
            Vec3 vec3 = (d > 1.0 ? relative.normalize() : relative).scale(motionScaler);
            float sin = Mth.sin(facing * (float) (Math.PI / 180.0));
            float cos = Mth.cos(facing * (float) (Math.PI / 180.0));
            return new Vec3(vec3.x * cos - vec3.z * sin, vec3.y, vec3.z * cos + vec3.x * sin);
        }
    }

    @Deprecated
    public float getLightLevelDependentMagicValue() {
        return this.level().hasChunkAt(this.getBlockX(), this.getBlockZ())
            ? this.level().getLightLevelDependentMagicValue(BlockPos.containing(this.getX(), this.getEyeY(), this.getZ()))
            : 0.0F;
    }

    public void absSnapTo(double x, double y, double z, float yRot, float xRot) {
        this.absSnapTo(x, y, z);
        this.absSnapRotationTo(yRot, xRot);
    }

    public void absSnapRotationTo(float yRot, float xRot) {
        this.setYRot(yRot % 360.0F);
        this.setXRot(Mth.clamp(xRot, -90.0F, 90.0F) % 360.0F);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        this.setYHeadRot(yRot);
    }

    public void absSnapTo(double x, double y, double z) {
        double d = Mth.clamp(x, -3.0E7, 3.0E7);
        double d1 = Mth.clamp(z, -3.0E7, 3.0E7);
        this.xo = d;
        this.yo = y;
        this.zo = d1;
        this.setPos(d, y, d1);
        if (this.valid) {
            this.level.getChunk((int)Math.floor(this.getX()) >> 4, (int)Math.floor(this.getZ()) >> 4);
        }
    }

    public void snapTo(Vec3 pos) {
        this.snapTo(pos.x, pos.y, pos.z);
    }

    public void snapTo(double x, double y, double z) {
        this.snapTo(x, y, z, this.getYRot(), this.getXRot());
    }

    public void snapTo(BlockPos pos, float yRot, float xRot) {
        this.snapTo(pos.getBottomCenter(), yRot, xRot);
    }

    public void snapTo(Vec3 pos, float yRot, float xRot) {
        this.snapTo(pos.x, pos.y, pos.z, yRot, xRot);
    }

    public void snapTo(double x, double y, double z, float yRot, float xRot) {
        this.setPosRaw(x, y, z);
        this.setYRot(yRot);
        this.setXRot(xRot);
        this.setOldPosAndRot();
        this.reapplyPosition();
        this.setYHeadRot(yRot);
    }

    public final void setOldPosAndRot() {
        this.setOldPos();
        this.setOldRot();
    }

    public final void setOldPosAndRot(Vec3 pos, float yRot, float xRot) {
        this.setOldPos(pos);
        this.setOldRot(yRot, xRot);
    }

    protected void setOldPos() {
        this.setOldPos(this.position);
    }

    public void setOldRot() {
        this.setOldRot(this.getYRot(), this.getXRot());
    }

    private void setOldPos(Vec3 pos) {
        this.xo = this.xOld = pos.x;
        this.yo = this.yOld = pos.y;
        this.zo = this.zOld = pos.z;
    }

    private void setOldRot(float yRot, float xRot) {
        this.yRotO = yRot;
        this.xRotO = xRot;
    }

    public final Vec3 oldPosition() {
        return new Vec3(this.xOld, this.yOld, this.zOld);
    }

    public float distanceTo(Entity entity) {
        float f = (float)(this.getX() - entity.getX());
        float f1 = (float)(this.getY() - entity.getY());
        float f2 = (float)(this.getZ() - entity.getZ());
        return Mth.sqrt(f * f + f1 * f1 + f2 * f2);
    }

    public double distanceToSqr(double x, double y, double z) {
        double d = this.getX() - x;
        double d1 = this.getY() - y;
        double d2 = this.getZ() - z;
        return d * d + d1 * d1 + d2 * d2;
    }

    public double distanceToSqr(Entity entity) {
        return this.distanceToSqr(entity.position());
    }

    public double distanceToSqr(Vec3 pos) {
        double d = this.getX() - pos.x;
        double d1 = this.getY() - pos.y;
        double d2 = this.getZ() - pos.z;
        return d * d + d1 * d1 + d2 * d2;
    }

    public void playerTouch(Player player) {
    }

    public void push(Entity entity) {
        if (!this.isPassengerOfSameVehicle(entity) && !entity.noPhysics && !this.noPhysics) {
            if (UlyxConfig.isBehaviorDisableEntityCollisions()) {
                return;
            }

            if ((this.level.paperConfig().collisions.onlyPlayersCollide || UlyxConfig.isBehaviorOnlyPlayersPushEntities())
                && !(entity instanceof ServerPlayer)
                && !(this instanceof ServerPlayer)) {
                return;
            }

            double d = entity.getX() - this.getX();
            double d1 = entity.getZ() - this.getZ();
            double max = Mth.absMax(d, d1);
            if (max >= 0.01F) {
                max = Math.sqrt(max);
                d /= max;
                d1 /= max;
                double d2 = 1.0 / max;
                if (d2 > 1.0) {
                    d2 = 1.0;
                }

                d *= d2;
                d1 *= d2;
                d *= 0.05F;
                d1 *= 0.05F;
                if (!this.isVehicle() && this.isPushable()) {
                    this.push(-d, 0.0, -d1);
                }

                if (!entity.isVehicle() && entity.isPushable()) {
                    entity.push(d, 0.0, d1);
                }
            }
        }
    }

    public void push(Vec3 vector) {
        if (vector.isFinite()) {
            this.push(vector.x, vector.y, vector.z);
        }
    }

    public void push(double x, double y, double z) {
        this.push(x, y, z, null);
    }

    public void push(double x, double y, double z, @Nullable Entity pushingEntity) {
        if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
            Vector delta = new Vector(x, y, z);
            if (pushingEntity != null) {
                EntityPushedByEntityAttackEvent event = new EntityPushedByEntityAttackEvent(
                    this.getBukkitEntity(), io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.PUSH, pushingEntity.getBukkitEntity(), delta
                );
                if (!event.callEvent()) {
                    return;
                }

                delta = event.getKnockback();
            }

            this.setDeltaMovement(this.getDeltaMovement().add(delta.getX(), delta.getY(), delta.getZ()));
            this.needsSync = true;
        }
    }

    protected void markHurt() {
        this.hurtMarked = true;
    }

    @Deprecated
    public final void hurt(DamageSource damageSource, float amount) {
        if (this.level instanceof ServerLevel serverLevel) {
            this.hurtServer(serverLevel, damageSource, amount);
        }
    }

    @Deprecated
    public final boolean hurtOrSimulate(DamageSource damageSource, float amount) {
        return this.level instanceof ServerLevel serverLevel ? this.hurtServer(serverLevel, damageSource, amount) : this.hurtClient(damageSource);
    }

    public abstract boolean hurtServer(ServerLevel var1, DamageSource var2, float var3);

    public boolean hurtClient(DamageSource damageSource) {
        return false;
    }

    public final Vec3 getViewVector(float partialTick) {
        return this.calculateViewVector(this.getViewXRot(partialTick), this.getViewYRot(partialTick));
    }

    public Direction getNearestViewDirection() {
        return Direction.getApproximateNearest(this.getViewVector(1.0F));
    }

    public float getViewXRot(float partialTick) {
        return this.getXRot(partialTick);
    }

    public float getViewYRot(float partialTick) {
        return this.getYRot(partialTick);
    }

    public float getXRot(float partialTick) {
        return partialTick == 1.0F ? this.getXRot() : Mth.lerp(partialTick, this.xRotO, this.getXRot());
    }

    public float getYRot(float partialTick) {
        return partialTick == 1.0F ? this.getYRot() : Mth.rotLerp(partialTick, this.yRotO, this.getYRot());
    }

    public final Vec3 calculateViewVector(float xRot, float yRot) {
        float f = xRot * (float) (Math.PI / 180.0);
        float f1 = -yRot * (float) (Math.PI / 180.0);
        float cos = Mth.cos(f1);
        float sin = Mth.sin(f1);
        float cos1 = Mth.cos(f);
        float sin1 = Mth.sin(f);
        return new Vec3(sin * cos1, -sin1, cos * cos1);
    }

    public final Vec3 getUpVector(float partialTick) {
        return this.calculateUpVector(this.getViewXRot(partialTick), this.getViewYRot(partialTick));
    }

    protected final Vec3 calculateUpVector(float xRot, float yRot) {
        return this.calculateViewVector(xRot - 90.0F, yRot);
    }

    public final Vec3 getEyePosition() {
        return new Vec3(this.getX(), this.getEyeY(), this.getZ());
    }

    public final Vec3 getEyePosition(float partialTick) {
        double d = Mth.lerp(partialTick, this.xo, this.getX());
        double d1 = Mth.lerp(partialTick, this.yo, this.getY()) + this.getEyeHeight();
        double d2 = Mth.lerp(partialTick, this.zo, this.getZ());
        return new Vec3(d, d1, d2);
    }

    public Vec3 getLightProbePosition(float partialTick) {
        return this.getEyePosition(partialTick);
    }

    public final Vec3 getPosition(float partialTick) {
        double d = Mth.lerp(partialTick, this.xo, this.getX());
        double d1 = Mth.lerp(partialTick, this.yo, this.getY());
        double d2 = Mth.lerp(partialTick, this.zo, this.getZ());
        return new Vec3(d, d1, d2);
    }

    public HitResult pick(double hitDistance, float partialTick, boolean hitFluids) {
        Vec3 eyePosition = this.getEyePosition(partialTick);
        Vec3 viewVector = this.getViewVector(partialTick);
        Vec3 vec3 = eyePosition.add(viewVector.x * hitDistance, viewVector.y * hitDistance, viewVector.z * hitDistance);
        return this.level()
            .clip(
                new ClipContext(
                    eyePosition,
                    vec3,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE,
                    hitFluids ? net.minecraft.world.level.ClipContext.Fluid.ANY : net.minecraft.world.level.ClipContext.Fluid.NONE,
                    this
                )
            );
    }

    public boolean canBeHitByProjectile() {
        return this.isAlive() && this.isPickable();
    }

    public boolean isPickable() {
        return false;
    }

    public boolean isPushable() {
        return this.isCollidable(false);
    }

    public boolean isCollidable(boolean ignoreClimbing) {
        return false;
    }

    public boolean canCollideWithBukkit(Entity entity) {
        return this.isPushable();
    }

    public void awardKillScore(Entity entity, DamageSource damageSource) {
        if (entity instanceof ServerPlayer) {
            CriteriaTriggers.ENTITY_KILLED_PLAYER.trigger((ServerPlayer)entity, this, damageSource);
        }
    }

    public boolean shouldRender(double x, double y, double z) {
        double d = this.getX() - x;
        double d1 = this.getY() - y;
        double d2 = this.getZ() - z;
        double d3 = d * d + d1 * d1 + d2 * d2;
        return this.shouldRenderAtSqrDistance(d3);
    }

    public boolean shouldRenderAtSqrDistance(double distance) {
        double size = this.getBoundingBox().getSize();
        if (Double.isNaN(size)) {
            size = 1.0;
        }

        size *= 64.0 * viewScale;
        return distance < size * size;
    }

    public boolean saveAsPassenger(ValueOutput output) {
        return this.saveAsPassenger(output, true, false, false);
    }

    public boolean saveAsPassenger(ValueOutput output, boolean includeAll, boolean includeNonSaveable, boolean forceSerialization) {
        if (this.removalReason != null && !this.removalReason.shouldSave() && !forceSerialization) {
            return false;
        } else {
            String encodeId = this.getEncodeId(includeNonSaveable);
            if ((this.persist || forceSerialization) && encodeId != null) {
                output.putString("id", encodeId);
                this.saveWithoutId(output, includeAll, includeNonSaveable, forceSerialization);
                return true;
            } else {
                return false;
            }
        }
    }

    public boolean save(ValueOutput output) {
        return !this.isPassenger() && this.saveAsPassenger(output);
    }

    public void saveWithoutId(ValueOutput output) {
        this.saveWithoutId(output, true, false, false);
    }

    public void saveWithoutId(ValueOutput output, boolean includeAll, boolean includeNonSaveable, boolean forceSerialization) {
        try {
            if (includeAll) {
                if (this.vehicle != null) {
                    output.store("Pos", Vec3.CODEC, new Vec3(this.vehicle.getX(), this.getY(), this.vehicle.getZ()));
                } else {
                    output.store("Pos", Vec3.CODEC, this.position());
                }
            }

            output.store("Motion", Vec3.CODEC, this.getDeltaMovement());
            if (Float.isNaN(this.yRot)) {
                this.yRot = 0.0F;
            }

            if (Float.isNaN(this.xRot)) {
                this.xRot = 0.0F;
            }

            output.store("Rotation", Vec2.CODEC, new Vec2(this.getYRot(), this.getXRot()));
            output.putDouble("fall_distance", this.fallDistance);
            output.putShort("Fire", (short)this.remainingFireTicks);
            output.putShort("Air", (short)this.getAirSupply());
            output.putBoolean("OnGround", this.onGround());
            output.putBoolean("Invulnerable", this.invulnerable);
            output.putInt("PortalCooldown", this.portalCooldown);
            if (includeAll) {
                output.store("UUID", UUIDUtil.CODEC, this.getUUID());
                output.putLong("WorldUUIDLeast", this.level.getWorld().getUID().getLeastSignificantBits());
                output.putLong("WorldUUIDMost", this.level.getWorld().getUID().getMostSignificantBits());
            }

            output.putInt("Bukkit.updateLevel", 2);
            if (!this.persist) {
                output.putBoolean("Bukkit.persist", this.persist);
            }

            if (!this.visibleByDefault) {
                output.putBoolean("Bukkit.visibleByDefault", this.visibleByDefault);
            }

            if (this.persistentInvisibility) {
                output.putBoolean("Bukkit.invisible", this.persistentInvisibility);
            }

            if (this.maxAirTicks != this.getDefaultMaxAirSupply()) {
                output.putInt("Bukkit.MaxAirSupply", this.getMaxAirSupply());
            }

            output.putInt("Spigot.ticksLived", this.totalEntityAge);
            output.storeNullable("CustomName", ComponentSerialization.CODEC, this.getCustomName());
            if (this.isCustomNameVisible()) {
                output.putBoolean("CustomNameVisible", this.isCustomNameVisible());
            }

            if (this.isSilent()) {
                output.putBoolean("Silent", this.isSilent());
            }

            if (this.isNoGravity()) {
                output.putBoolean("NoGravity", this.isNoGravity());
            }

            if (this.hasGlowingTag) {
                output.putBoolean("Glowing", true);
            }

            int ticksFrozen = this.getTicksFrozen();
            if (ticksFrozen > 0) {
                output.putInt("TicksFrozen", this.getTicksFrozen());
            }

            if (this.visualFire.equals(TriState.TRUE)) {
                output.putBoolean("HasVisualFire", true);
            }

            if (this.visualFire != TriState.NOT_SET) {
                output.putString("Paper.FireOverride", this.visualFire.name());
            }

            if (!this.tags.isEmpty()) {
                output.store("Tags", TAG_LIST_CODEC, List.copyOf(this.tags));
            }

            if (!this.customData.isEmpty()) {
                output.store("data", CustomData.CODEC, this.customData);
            }

            this.addAdditionalSaveData(output, includeAll);
            if (this.isVehicle()) {
                ValueOutputList valueOutputList = output.childrenList("Passengers");

                for (Entity entity : this.getPassengers()) {
                    ValueOutput valueOutput = valueOutputList.addChild();
                    if (!entity.saveAsPassenger(valueOutput, includeAll, includeNonSaveable, forceSerialization)) {
                        valueOutputList.discardLast();
                    }
                }

                if (valueOutputList.isEmpty()) {
                    output.discard("Passengers");
                }
            }

            if (this.bukkitEntity != null) {
                this.bukkitEntity.storeBukkitValues(output);
            }

            if (this.origin != null) {
                UUID originWorld = this.originWorld != null ? this.originWorld : (this.level != null ? this.level.getWorld().getUID() : null);
                if (originWorld != null) {
                    output.store("Paper.OriginWorld", UUIDUtil.CODEC, originWorld);
                }

                output.store("Paper.Origin", Vec3.CODEC, this.origin);
            }

            if (this.spawnReason != null) {
                output.putString("Paper.SpawnReason", this.spawnReason.name());
            }

            if (this.spawnedViaMobSpawner) {
                output.putBoolean("Paper.FromMobSpawner", true);
            }

            if (this.fromNetherPortal) {
                output.putBoolean("Paper.FromNetherPortal", true);
            }

            if (this.freezeLocked) {
                output.putBoolean("Paper.FreezeLock", true);
            }
        } catch (Throwable var10) {
            CrashReport crashReport = CrashReport.forThrowable(var10, "Saving entity NBT");
            CrashReportCategory crashReportCategory = crashReport.addCategory("Entity being saved");
            this.fillCrashReportCategory(crashReportCategory);
            throw new ReportedException(crashReport);
        }
    }

    public void load(ValueInput input) {
        try {
            Vec3 vec3 = input.read("Pos", Vec3.CODEC).orElse(Vec3.ZERO);
            Vec3 vec31 = input.read("Motion", Vec3.CODEC).orElse(Vec3.ZERO);
            Vec2 vec2 = input.read("Rotation", Vec2.CODEC).orElse(Vec2.ZERO);
            this.setDeltaMovement(Math.abs(vec31.x) > 10.0 ? 0.0 : vec31.x, Math.abs(vec31.y) > 10.0 ? 0.0 : vec31.y, Math.abs(vec31.z) > 10.0 ? 0.0 : vec31.z);
            this.needsSync = true;
            double d = 3.0000512E7;
            this.setPosRaw(Mth.clamp(vec3.x, -3.0000512E7, 3.0000512E7), Mth.clamp(vec3.y, -2.0E7, 2.0E7), Mth.clamp(vec3.z, -3.0000512E7, 3.0000512E7));
            this.setYRot(vec2.x);
            this.setXRot(vec2.y);
            this.setOldPosAndRot();
            this.setYHeadRot(this.getYRot());
            this.setYBodyRot(this.getYRot());
            this.fallDistance = input.getDoubleOr("fall_distance", 0.0);
            this.remainingFireTicks = input.getShortOr("Fire", (short)0);
            this.setAirSupply(input.getIntOr("Air", this.getMaxAirSupply()));
            this.onGround = input.getBooleanOr("OnGround", false);
            this.invulnerable = input.getBooleanOr("Invulnerable", false);
            this.portalCooldown = input.getIntOr("PortalCooldown", 0);
            input.read("UUID", UUIDUtil.CODEC).ifPresent(uuid -> {
                this.uuid = uuid;
                this.stringUUID = this.uuid.toString();
            });
            if (!Double.isFinite(this.getX()) || !Double.isFinite(this.getY()) || !Double.isFinite(this.getZ())) {
                throw new IllegalStateException("Entity has invalid position");
            } else if (Double.isFinite(this.getYRot()) && Double.isFinite(this.getXRot())) {
                this.reapplyPosition();
                this.setRot(this.getYRot(), this.getXRot());
                this.setCustomName((Component)input.read("CustomName", ComponentSerialization.CODEC).orElse(null));
                this.setCustomNameVisible(input.getBooleanOr("CustomNameVisible", false));
                this.setSilent(input.getBooleanOr("Silent", false));
                this.setNoGravity(input.getBooleanOr("NoGravity", false));
                this.setGlowingTag(input.getBooleanOr("Glowing", false));
                this.setTicksFrozen(input.getIntOr("TicksFrozen", 0));
                input.getString("Paper.FireOverride").ifPresentOrElse(override -> {
                    try {
                        this.visualFire = TriState.valueOf(override);
                    } catch (Exception var3x) {
                        LOGGER.error("Unknown fire override {} for {}", override, this);
                    }
                }, () -> this.visualFire = input.read("HasVisualFire", Codec.BOOL).<TriState>map(TriState::byBoolean).orElse(TriState.NOT_SET));
                this.customData = input.read("data", CustomData.CODEC).orElse(CustomData.EMPTY);
                this.tags.clear();
                input.read("Tags", TAG_LIST_CODEC).ifPresent(this.tags::addAll);
                this.readAdditionalSaveData(input);
                if (this.repositionEntityAfterLoad()) {
                    this.reapplyPosition();
                }

                if (this instanceof LivingEntity) {
                    this.totalEntityAge = input.getIntOr("Spigot.ticksLived", 0);
                }

                this.persist = input.getBooleanOr("Bukkit.persist", true);
                this.visibleByDefault = input.getBooleanOr("Bukkit.visibleByDefault", true);
                this.maxAirTicks = input.getIntOr("Bukkit.MaxAirSupply", this.maxAirTicks);
                this.getBukkitEntity().readBukkitValues(input);
                input.read("Bukkit.invisible", Codec.BOOL).ifPresent(bukkitInvisible -> {
                    this.setInvisible(bukkitInvisible);
                    this.persistentInvisibility = bukkitInvisible;
                });
                Optional<Vec3> originVec = input.read("Paper.Origin", Vec3.CODEC);
                if (originVec.isPresent()) {
                    this.originWorld = input.read("Paper.OriginWorld", UUIDUtil.CODEC).orElse(this.level != null ? this.level.getWorld().getUID() : null);
                    this.origin = originVec.get();
                }

                this.spawnedViaMobSpawner = input.getBooleanOr("Paper.FromMobSpawner", false);
                this.fromNetherPortal = input.getBooleanOr("Paper.FromNetherPortal", false);
                input.getString("Paper.SpawnReason").ifPresent(spawnReasonName -> {
                    try {
                        this.spawnReason = SpawnReason.valueOf(spawnReasonName);
                    } catch (Exception var3x) {
                        LOGGER.error("Unknown SpawnReason " + spawnReasonName + " for " + this);
                    }
                });
                if (this.spawnReason == null) {
                    if (this.spawnedViaMobSpawner) {
                        this.spawnReason = SpawnReason.SPAWNER;
                    } else if (this instanceof Mob
                        && (this instanceof Animal || this instanceof AbstractFish)
                        && !((Mob)this).removeWhenFarAway(0.0)
                        && !input.getBooleanOr("PersistenceRequired", false)) {
                        this.spawnReason = SpawnReason.NATURAL;
                    }
                }

                if (this.spawnReason == null) {
                    this.spawnReason = SpawnReason.DEFAULT;
                }

                this.freezeLocked = input.getBooleanOr("Paper.FreezeLock", false);
            } else {
                throw new IllegalStateException("Entity has invalid rotation");
            }
        } catch (Throwable var8) {
            CrashReport crashReport = CrashReport.forThrowable(var8, "Loading entity NBT");
            CrashReportCategory crashReportCategory = crashReport.addCategory("Entity being loaded");
            this.fillCrashReportCategory(crashReportCategory);
            throw new ReportedException(crashReport);
        }
    }

    protected boolean repositionEntityAfterLoad() {
        return true;
    }

    public final @Nullable String getEncodeId() {
        return this.getEncodeId(false);
    }

    public final @Nullable String getEncodeId(boolean includeNonSaveable) {
        EntityType<?> type = this.getType();
        Identifier key = EntityType.getKey(type);
        return !type.canSerialize() && !includeNonSaveable ? null : key.toString();
    }

    protected abstract void readAdditionalSaveData(ValueInput var1);

    protected void addAdditionalSaveData(ValueOutput output, boolean includeAll) {
        this.addAdditionalSaveData(output);
    }

    protected abstract void addAdditionalSaveData(ValueOutput var1);

    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemLike item) {
        return this.spawnAtLocation(level, new ItemStack(item), 0.0F);
    }

    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack) {
        return this.spawnAtLocation(level, stack, 0.0F);
    }

    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, Vec3 offset) {
        return this.spawnAtLocation(level, stack, offset, null);
    }

    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, Vec3 offset, @Nullable Consumer<? super ItemEntity> delayedAddConsumer) {
        if (stack.isEmpty()) {
            return null;
        } else if (this instanceof LivingEntity && !this.forceDrops) {
            ((LivingEntity)this).drops.add(new Entity.DefaultDrop(stack, itemStack -> {
                ItemEntity itemEntityx = new ItemEntity(this.level, this.getX() + offset.x, this.getY() + offset.y, this.getZ() + offset.z, itemStack);
                itemEntityx.setDefaultPickUpDelay();
                this.level.addFreshEntity(itemEntityx);
                if (delayedAddConsumer != null) {
                    delayedAddConsumer.accept(itemEntityx);
                }
            }));
            return null;
        } else {
            ItemEntity itemEntity = new ItemEntity(level, this.getX() + offset.x, this.getY() + offset.y, this.getZ() + offset.z, stack);
            itemEntity.setDefaultPickUpDelay();
            return this.spawnAtLocation(level, itemEntity);
        }
    }

    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemEntity itemEntity) {
        EntityDropItemEvent event = new EntityDropItemEvent(this.getBukkitEntity(), (Item)itemEntity.getBukkitEntity());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return null;
        } else {
            level.addFreshEntity(itemEntity);
            return itemEntity;
        }
    }

    public @Nullable ItemEntity spawnAtLocation(ServerLevel level, ItemStack stack, float yOffset) {
        return this.spawnAtLocation(level, stack, new Vec3(0.0, yOffset, 0.0));
    }

    public boolean isAlive() {
        return !this.isRemoved();
    }

    public boolean isInWall() {
        if (this.noPhysics) {
            return false;
        } else {
            double reducedWith = this.dimensions.width() * 0.8F;
            AABB boundingBox = AABB.ofSize(this.getEyePosition(), reducedWith, 1.0E-6, reducedWith);
            Level world = this.level;
            if (CollisionUtil.isEmpty(boundingBox)) {
                return false;
            } else {
                int minBlockX = Mth.floor(boundingBox.minX);
                int minBlockY = Mth.floor(boundingBox.minY);
                int minBlockZ = Mth.floor(boundingBox.minZ);
                int maxBlockX = Mth.floor(boundingBox.maxX);
                int maxBlockY = Mth.floor(boundingBox.maxY);
                int maxBlockZ = Mth.floor(boundingBox.maxZ);
                int minChunkX = minBlockX >> 4;
                int minChunkY = minBlockY >> 4;
                int minChunkZ = minBlockZ >> 4;
                int maxChunkX = maxBlockX >> 4;
                int maxChunkY = maxBlockY >> 4;
                int maxChunkZ = maxBlockZ >> 4;
                int minSection = WorldUtil.getMinSection(world);
                ChunkSource chunkSource = world.getChunkSource();
                MutableBlockPos mutablePos = new MutableBlockPos();

                for (int currChunkZ = minChunkZ; currChunkZ <= maxChunkZ; currChunkZ++) {
                    for (int currChunkX = minChunkX; currChunkX <= maxChunkX; currChunkX++) {
                        LevelChunkSection[] sections = chunkSource.getChunk(currChunkX, currChunkZ, ChunkStatus.FULL, true).getSections();

                        for (int currChunkY = minChunkY; currChunkY <= maxChunkY; currChunkY++) {
                            int sectionIdx = currChunkY - minSection;
                            if (sectionIdx >= 0 && sectionIdx < sections.length) {
                                LevelChunkSection section = sections[sectionIdx];
                                if (!section.hasOnlyAir()) {
                                    PalettedContainer<BlockState> blocks = section.states;
                                    int minXIterate = currChunkX == minChunkX ? minBlockX & 15 : 0;
                                    int maxXIterate = currChunkX == maxChunkX ? maxBlockX & 15 : 15;
                                    int minZIterate = currChunkZ == minChunkZ ? minBlockZ & 15 : 0;
                                    int maxZIterate = currChunkZ == maxChunkZ ? maxBlockZ & 15 : 15;
                                    int minYIterate = currChunkY == minChunkY ? minBlockY & 15 : 0;
                                    int maxYIterate = currChunkY == maxChunkY ? maxBlockY & 15 : 15;

                                    for (int currY = minYIterate; currY <= maxYIterate; currY++) {
                                        int blockY = currY | currChunkY << 4;
                                        mutablePos.setY(blockY);

                                        for (int currZ = minZIterate; currZ <= maxZIterate; currZ++) {
                                            int blockZ = currZ | currChunkZ << 4;
                                            mutablePos.setZ(blockZ);

                                            for (int currX = minXIterate; currX <= maxXIterate; currX++) {
                                                int blockX = currX | currChunkX << 4;
                                                mutablePos.setX(blockX);
                                                BlockState blockState = (BlockState)blocks.get(currX | currZ << 4 | currY << 8);
                                                if (!blockState.moonrise$emptyCollisionShape() && blockState.isSuffocating(world, mutablePos)) {
                                                    VoxelShape collisionShape = blockState.getCollisionShape(world, mutablePos);
                                                    if (!collisionShape.isEmpty()) {
                                                        AABB toCollide = boundingBox.move(-blockX, -blockY, -blockZ);
                                                        AABB singleAABB = collisionShape.moonrise$getSingleAABBRepresentation();
                                                        if (singleAABB != null) {
                                                            if (CollisionUtil.voxelShapeIntersect(singleAABB, toCollide)) {
                                                                return true;
                                                            }
                                                        } else if (CollisionUtil.voxelShapeIntersectNoEmpty(collisionShape, toCollide)) {
                                                            return true;
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                return false;
            }
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide()
            && player.isSecondaryUseActive()
            && this instanceof Leashable leashable
            && leashable.canBeLeashed()
            && this.isAlive()
            && !(this instanceof LivingEntity livingEntity && livingEntity.isBaby())) {
            List<Leashable> list = Leashable.leashableInArea(this, leashable3 -> leashable3.getLeashHolder() == player);
            if (!list.isEmpty()) {
                boolean flag = false;

                for (Leashable leashable1 : list) {
                    if (leashable1.canHaveALeashAttachedTo(this)) {
                        PlayerLeashEntityEvent event = CraftEventFactory.callPlayerLeashEntityEvent(leashable1, this, player, hand);
                        if (event == null || !event.isCancelled()) {
                            leashable1.setLeashedTo(this, true);
                            flag = true;
                        }
                    }
                }

                if (flag) {
                    this.level().gameEvent(GameEvent.ENTITY_ACTION, this.blockPosition(), Context.of(player));
                    this.playSound(SoundEvents.LEAD_TIED);
                    return InteractionResult.SUCCESS_SERVER.withoutItem();
                }
            }
        }

        ItemStack itemInHand = player.getItemInHand(hand);
        if (itemInHand.is(Items.SHEARS) && this.shearOffAllLeashConnections(player, hand)) {
            itemInHand.hurtAndBreak(1, player, hand);
            return InteractionResult.SUCCESS;
        } else if (this instanceof Mob mob
            && itemInHand.is(Items.SHEARS)
            && mob.canShearEquipment(player)
            && !player.isSecondaryUseActive()
            && this.attemptToShearEquipment(player, hand, itemInHand, mob)) {
            return InteractionResult.SUCCESS;
        } else {
            if (this.isAlive() && this instanceof Leashable leashable2) {
                if (leashable2.getLeashHolder() == player) {
                    if (!this.level().isClientSide()) {
                        if (!CraftEventFactory.handlePlayerUnleashEntityEvent(leashable2, player, hand, !player.hasInfiniteMaterials(), true)) {
                            return InteractionResult.PASS;
                        }

                        this.gameEvent(GameEvent.ENTITY_INTERACT, player);
                        this.playSound(SoundEvents.LEAD_UNTIED);
                    }

                    return InteractionResult.SUCCESS.withoutItem();
                }

                ItemStack itemInHand1 = player.getItemInHand(hand);
                if (itemInHand1.is(Items.LEAD) && !(leashable2.getLeashHolder() instanceof Player)) {
                    if (this.level().isClientSide()) {
                        return InteractionResult.CONSUME;
                    }

                    if (leashable2.canHaveALeashAttachedTo(player)) {
                        if (leashable2.isLeashed() && !CraftEventFactory.handlePlayerUnleashEntityEvent(leashable2, player, hand, true, true)) {
                            return InteractionResult.PASS;
                        }

                        if (CraftEventFactory.callPlayerLeashEntityEvent(this, player, player, hand).isCancelled()) {
                            ((ServerPlayer)player).connection.send(new ClientboundSetEntityLinkPacket(this, leashable2.getLeashHolder()));
                            return InteractionResult.PASS;
                        }

                        leashable2.setLeashedTo(player, true);
                        this.playSound(SoundEvents.LEAD_TIED);
                        itemInHand1.shrink(1);
                        return InteractionResult.SUCCESS_SERVER;
                    }
                }
            }

            return InteractionResult.PASS;
        }
    }

    public boolean shearOffAllLeashConnections(@Nullable Player player) {
        return this.shearOffAllLeashConnections(player, null);
    }

    public boolean shearOffAllLeashConnections(@Nullable Player player, @Nullable InteractionHand interactionHand) {
        boolean flag = this.dropAllLeashConnections(player, interactionHand);
        if (flag && this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.SHEARS_SNIP, player != null ? player.getSoundSource() : this.getSoundSource());
        }

        return flag;
    }

    public boolean dropAllLeashConnections(@Nullable Player player) {
        return this.dropAllLeashConnections(player, null);
    }

    public boolean dropAllLeashConnections(@Nullable Player player, @Nullable InteractionHand interactionHand) {
        List<Leashable> list = Leashable.leashableLeashedTo(this);
        boolean flag = false;
        if (this instanceof Leashable leashable && leashable.isLeashed()) {
            flag |= CraftEventFactory.handlePlayerUnleashEntityEvent(this, player, interactionHand, true, true);
        }

        for (Leashable leashable1 : list) {
            flag |= CraftEventFactory.handlePlayerUnleashEntityEvent(leashable1, player, interactionHand, true, true);
        }

        if (flag) {
            this.gameEvent(GameEvent.SHEAR, player);
            return true;
        } else {
            return false;
        }
    }

    private boolean attemptToShearEquipment(Player player, InteractionHand hand, ItemStack stack, Mob mob) {
        for (EquipmentSlot equipmentSlot : EquipmentSlot.VALUES) {
            ItemStack itemBySlot = mob.getItemBySlot(equipmentSlot);
            Equippable equippable = (Equippable)itemBySlot.get(DataComponents.EQUIPPABLE);
            if (equippable != null
                && equippable.canBeSheared()
                && (!EnchantmentHelper.has(itemBySlot, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE) || player.isCreative())) {
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
                Vec3 average = this.dimensions.attachments().getAverage(EntityAttachment.PASSENGER);
                mob.setItemSlotAndDropWhenKilled(equipmentSlot, ItemStack.EMPTY);
                this.gameEvent(GameEvent.SHEAR, player);
                this.playSound((SoundEvent)equippable.shearingSound().value());
                if (this.level() instanceof ServerLevel serverLevel) {
                    this.forceDrops = true;
                    this.spawnAtLocation(serverLevel, itemBySlot, average);
                    this.forceDrops = false;
                    CriteriaTriggers.PLAYER_SHEARED_EQUIPMENT.trigger((ServerPlayer)player, itemBySlot, mob);
                }

                return true;
            }
        }

        return false;
    }

    public boolean canCollideWith(Entity entity) {
        return entity.canBeCollidedWith(this) && !this.isPassengerOfSameVehicle(entity);
    }

    public boolean canBeCollidedWith(@Nullable Entity entity) {
        return false;
    }

    public void rideTick() {
        this.setDeltaMovement(Vec3.ZERO);
        this.tick();
        if (this.isPassenger()) {
            this.getVehicle().positionRider(this);
        }
    }

    public final void positionRider(Entity passenger) {
        if (this.hasPassenger(passenger)) {
            this.positionRider(passenger, Entity::setPos);
        }
    }

    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        Vec3 passengerRidingPosition = this.getPassengerRidingPosition(passenger);
        Vec3 vehicleAttachmentPoint = passenger.getVehicleAttachmentPoint(this);
        callback.accept(
            passenger,
            passengerRidingPosition.x - vehicleAttachmentPoint.x,
            passengerRidingPosition.y - vehicleAttachmentPoint.y,
            passengerRidingPosition.z - vehicleAttachmentPoint.z
        );
    }

    public void onPassengerTurned(Entity entityToUpdate) {
    }

    public Vec3 getVehicleAttachmentPoint(Entity entity) {
        return this.getAttachments().get(EntityAttachment.VEHICLE, 0, this.yRot);
    }

    public Vec3 getPassengerRidingPosition(Entity entity) {
        return this.position().add(this.getPassengerAttachmentPoint(entity, this.dimensions, 1.0F));
    }

    protected Vec3 getPassengerAttachmentPoint(Entity entity, EntityDimensions dimensions, float partialTick) {
        return getDefaultPassengerAttachmentPoint(this, entity, dimensions.attachments());
    }

    protected static Vec3 getDefaultPassengerAttachmentPoint(Entity vehicle, Entity passenger, EntityAttachments attachments) {
        int index = vehicle.getPassengers().indexOf(passenger);
        return attachments.getClamped(EntityAttachment.PASSENGER, index, vehicle.yRot);
    }

    public final boolean startRiding(Entity entity) {
        return this.startRiding(entity, false, true);
    }

    public boolean showVehicleHealth() {
        return this instanceof LivingEntity;
    }

    public boolean startRiding(Entity entity, boolean force, boolean triggerEvents) {
        if (entity == this.vehicle || entity.level != this.level) {
            return false;
        } else if (!entity.couldAcceptPassenger()) {
            return false;
        } else if (!force && !this.level().isClientSide() && !entity.type.canSerialize()) {
            return false;
        } else {
            for (Entity entity1 = entity; entity1.vehicle != null; entity1 = entity1.vehicle) {
                if (entity1.vehicle == this) {
                    return false;
                }
            }

            if (force || this.canRide(entity) && entity.canAddPassenger(this)) {
                if (entity.getBukkitEntity() instanceof Vehicle && this.getBukkitEntity() instanceof org.bukkit.entity.LivingEntity) {
                    VehicleEnterEvent event = new VehicleEnterEvent((Vehicle)entity.getBukkitEntity(), this.getBukkitEntity());
                    if (this.valid) {
                        Bukkit.getPluginManager().callEvent(event);
                    }

                    if (event.isCancelled()) {
                        return false;
                    }
                }

                EntityMountEvent eventx = new EntityMountEvent(this.getBukkitEntity(), entity.getBukkitEntity());
                if (this.valid) {
                    Bukkit.getPluginManager().callEvent(eventx);
                }

                if (eventx.isCancelled()) {
                    return false;
                } else {
                    if (this.isPassenger()) {
                        this.stopRiding();
                    }

                    this.setPose(Pose.STANDING);
                    this.vehicle = entity;
                    this.vehicle.addPassenger(this);
                    if (triggerEvents) {
                        this.level().gameEvent(this, GameEvent.ENTITY_MOUNT, this.vehicle.position);
                        entity.getIndirectPassengersStream()
                            .filter(entity2 -> entity2 instanceof ServerPlayer)
                            .forEach(entity2 -> CriteriaTriggers.START_RIDING_TRIGGER.trigger((ServerPlayer)entity2));
                    }

                    return true;
                }
            } else {
                return false;
            }
        }
    }

    protected boolean canRide(Entity vehicle) {
        return !this.isShiftKeyDown() && this.boardingCooldown <= 0;
    }

    public void ejectPassengers() {
        for (int i = this.passengers.size() - 1; i >= 0; i--) {
            ((Entity)this.passengers.get(i)).stopRiding();
        }
    }

    public void removeVehicle() {
        this.removeVehicle(false);
    }

    public void removeVehicle(boolean suppressCancellation) {
        if (this.vehicle != null) {
            Entity entity = this.vehicle;
            this.vehicle = null;
            if (!entity.removePassenger(this, suppressCancellation)) {
                this.vehicle = entity;
            }

            Entity.RemovalReason removalReason = this.getRemovalReason();
            if (removalReason == null || removalReason.shouldDestroy()) {
                this.level().gameEvent(this, GameEvent.ENTITY_DISMOUNT, entity.position);
            }
        }
    }

    public void stopRiding() {
        this.stopRiding(false);
    }

    public void stopRiding(boolean suppressCancellation) {
        this.removeVehicle(suppressCancellation);
    }

    protected void addPassenger(Entity passenger) {
        if (passenger.getVehicle() != this) {
            throw new IllegalStateException("Use x.startRiding(y), not y.addPassenger(x)");
        } else {
            if (this.passengers.isEmpty()) {
                this.passengers = ImmutableList.of(passenger);
            } else {
                List<Entity> list = Lists.newArrayList(this.passengers);
                if (!this.level().isClientSide() && passenger instanceof Player && !(this.getFirstPassenger() instanceof Player)) {
                    list.add(0, passenger);
                } else {
                    list.add(passenger);
                }

                this.passengers = ImmutableList.copyOf(list);
            }
        }
    }

    protected boolean removePassenger(Entity passenger) {
        return this.removePassenger(passenger, false);
    }

    protected boolean removePassenger(Entity passenger, boolean suppressCancellation) {
        if (passenger.getVehicle() == this) {
            throw new IllegalStateException("Use x.stopRiding(y), not y.removePassenger(x)");
        } else {
            CraftEntity craft = (CraftEntity)passenger.getBukkitEntity().getVehicle();
            Entity orig = craft == null ? null : craft.getHandle();
            if (this.getBukkitEntity() instanceof Vehicle && passenger.getBukkitEntity() instanceof org.bukkit.entity.LivingEntity) {
                VehicleExitEvent event = new VehicleExitEvent(
                    (Vehicle)this.getBukkitEntity(), (org.bukkit.entity.LivingEntity)passenger.getBukkitEntity(), !suppressCancellation
                );
                if (this.valid) {
                    Bukkit.getPluginManager().callEvent(event);
                }

                CraftEntity craftn = (CraftEntity)passenger.getBukkitEntity().getVehicle();
                Entity n = craftn == null ? null : craftn.getHandle();
                if (event.isCancelled() || n != orig) {
                    return false;
                }
            }

            EntityDismountEvent eventx = new EntityDismountEvent(passenger.getBukkitEntity(), this.getBukkitEntity(), !suppressCancellation);
            if (this.valid) {
                Bukkit.getPluginManager().callEvent(eventx);
            }

            if (eventx.isCancelled()) {
                return false;
            } else {
                if (this.passengers.size() == 1 && this.passengers.get(0) == passenger) {
                    this.passengers = ImmutableList.of();
                } else {
                    this.passengers = this.passengers.stream().filter(entity -> entity != passenger).collect(ImmutableList.toImmutableList());
                }

                passenger.boardingCooldown = 60;
                return true;
            }
        }
    }

    protected boolean canAddPassenger(Entity passenger) {
        return this.passengers.isEmpty();
    }

    protected boolean couldAcceptPassenger() {
        return true;
    }

    public final boolean isInterpolating() {
        return this.getInterpolation() != null && this.getInterpolation().hasActiveInterpolation();
    }

    public final void moveOrInterpolateTo(Vec3 pos, float yRot, float xRot) {
        this.moveOrInterpolateTo(Optional.of(pos), Optional.of(yRot), Optional.of(xRot));
    }

    public final void moveOrInterpolateTo(float yRot, float xRot) {
        this.moveOrInterpolateTo(Optional.empty(), Optional.of(yRot), Optional.of(xRot));
    }

    public final void moveOrInterpolateTo(Vec3 pos) {
        this.moveOrInterpolateTo(Optional.of(pos), Optional.empty(), Optional.empty());
    }

    public final void moveOrInterpolateTo(Optional<Vec3> pos, Optional<Float> yRot, Optional<Float> xRot) {
        InterpolationHandler interpolation = this.getInterpolation();
        if (interpolation != null) {
            interpolation.interpolateTo(pos.orElse(interpolation.position()), yRot.orElse(interpolation.yRot()), xRot.orElse(interpolation.xRot()));
        } else {
            pos.ifPresent(this::setPos);
            yRot.ifPresent(_float -> this.setYRot(_float % 360.0F));
            xRot.ifPresent(_float -> this.setXRot(_float % 360.0F));
        }
    }

    public @Nullable InterpolationHandler getInterpolation() {
        return null;
    }

    public void lerpHeadTo(float yRot, int steps) {
        this.setYHeadRot(yRot);
    }

    public float getPickRadius() {
        return 0.0F;
    }

    public Vec3 getLookAngle() {
        return this.calculateViewVector(this.getXRot(), this.getYRot());
    }

    public Vec3 getHeadLookAngle() {
        return this.calculateViewVector(this.getXRot(), this.getYHeadRot());
    }

    public Vec3 getHandHoldingItemAngle(net.minecraft.world.item.Item item) {
        if (!(this instanceof Player player)) {
            return Vec3.ZERO;
        } else {
            boolean flag = player.getOffhandItem().is(item) && !player.getMainHandItem().is(item);
            HumanoidArm humanoidArm = flag ? player.getMainArm().getOpposite() : player.getMainArm();
            return this.calculateViewVector(0.0F, this.getYRot() + (humanoidArm == HumanoidArm.RIGHT ? 80 : -80)).scale(0.5);
        }
    }

    public Vec2 getRotationVector() {
        return new Vec2(this.getXRot(), this.getYRot());
    }

    public Vec3 getForward() {
        return Vec3.directionFromRotation(this.getRotationVector());
    }

    public void setAsInsidePortal(Portal portal, BlockPos pos) {
        if (this.isOnPortalCooldown()) {
            this.setPortalCooldown();
        } else if (this.portalProcess == null || !this.portalProcess.isSamePortal(portal)) {
            this.portalProcess = new PortalProcessor(portal, pos.immutable());
        } else if (!this.portalProcess.isInsidePortalThisTick()) {
            this.portalProcess.updateEntryPosition(pos.immutable());
            this.portalProcess.setAsInsidePortalThisTick(true);
        }
    }

    protected void handlePortal() {
        if (this.level() instanceof ServerLevel serverLevel) {
            this.processPortalCooldown();
            if (this.portalProcess != null) {
                if (this.portalProcess.processPortalTeleportation(serverLevel, this, this.canUsePortal(false))) {
                    ProfilerFiller profilerFiller = Profiler.get();
                    profilerFiller.push("portal");
                    this.setPortalCooldown();
                    TeleportTransition portalDestination = this.portalProcess.getPortalDestination(serverLevel, this);
                    if (portalDestination != null) {
                        ServerLevel level = portalDestination.newLevel();
                        if (serverLevel.isAllowedToEnterPortal(level) && (level.dimension() == serverLevel.dimension() || this.canTeleport(serverLevel, level))
                            )
                         {
                            this.teleport(portalDestination);
                        }
                    }

                    profilerFiller.pop();
                } else if (this.portalProcess.hasExpired()) {
                    this.portalProcess = null;
                }
            }
        }
    }

    public int getDimensionChangingDelay() {
        Entity firstPassenger = this.getFirstPassenger();
        return firstPassenger instanceof ServerPlayer ? firstPassenger.getDimensionChangingDelay() : 300;
    }

    public void lerpMotion(Vec3 movement) {
        this.setDeltaMovement(movement);
    }

    public void handleDamageEvent(DamageSource damageSource) {
    }

    public void handleEntityEvent(byte id) {
        switch (id) {
            case 53:
                HoneyBlock.showSlideParticles(this);
        }
    }

    public void animateHurt(float yaw) {
    }

    public boolean isOnFire() {
        boolean flag = this.level() != null && this.level().isClientSide();
        return !this.fireImmune() && (this.remainingFireTicks > 0 || flag && this.getSharedFlag(0));
    }

    public boolean isPassenger() {
        return this.getVehicle() != null;
    }

    public boolean isVehicle() {
        return !this.passengers.isEmpty();
    }

    public boolean dismountsUnderwater() {
        return this.getType().is(EntityTypeTags.DISMOUNTS_UNDERWATER);
    }

    public boolean canControlVehicle() {
        return !this.getType().is(EntityTypeTags.NON_CONTROLLING_RIDER);
    }

    public void setShiftKeyDown(boolean keyDown) {
        this.setSharedFlag(1, keyDown);
    }

    public boolean isShiftKeyDown() {
        return this.getSharedFlag(1);
    }

    public boolean isSteppingCarefully() {
        return this.isShiftKeyDown();
    }

    public boolean isSuppressingBounce() {
        return this.isShiftKeyDown();
    }

    public boolean isDiscrete() {
        return this.isShiftKeyDown();
    }

    public boolean isDescending() {
        return this.isShiftKeyDown();
    }

    public boolean isCrouching() {
        return this.hasPose(Pose.CROUCHING);
    }

    public boolean isSprinting() {
        return this.getSharedFlag(3);
    }

    public void setSprinting(boolean sprinting) {
        this.setSharedFlag(3, sprinting);
    }

    public boolean isSwimming() {
        return this.getSharedFlag(4);
    }

    public boolean isVisuallySwimming() {
        return this.hasPose(Pose.SWIMMING);
    }

    public boolean isVisuallyCrawling() {
        return this.isVisuallySwimming() && !this.isInWater();
    }

    public void setSwimming(boolean swimming) {
        if (!this.valid
            || this.isSwimming() == swimming
            || !(this instanceof LivingEntity)
            || !CraftEventFactory.callToggleSwimEvent((LivingEntity)this, swimming).isCancelled()) {
            this.setSharedFlag(4, swimming);
        }
    }

    public final boolean hasGlowingTag() {
        return this.hasGlowingTag;
    }

    public final void setGlowingTag(boolean hasGlowingTag) {
        this.hasGlowingTag = hasGlowingTag;
        this.setSharedFlag(6, this.isCurrentlyGlowing());
    }

    public boolean isCurrentlyGlowing() {
        return this.level().isClientSide() ? this.getSharedFlag(6) : this.hasGlowingTag;
    }

    public boolean isInvisible() {
        return this.getSharedFlag(5);
    }

    public boolean isInvisibleTo(Player player) {
        if (player.isSpectator()) {
            return false;
        } else {
            Team team = this.getTeam();
            return (team == null || player == null || player.getTeam() != team || !team.canSeeFriendlyInvisibles()) && this.isInvisible();
        }
    }

    public boolean isOnRails() {
        return false;
    }

    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> listenerConsumer) {
    }

    public @Nullable PlayerTeam getTeam() {
        return !this.level().paperConfig().scoreboards.allowNonPlayerEntitiesOnScoreboards && !(this instanceof Player)
            ? null
            : this.level().getScoreboard().getPlayersTeam(this.getScoreboardName());
    }

    public final boolean isAlliedTo(@Nullable Entity entity) {
        return entity != null && (this == entity || this.considersEntityAsAlly(entity) || entity.considersEntityAsAlly(this));
    }

    protected boolean considersEntityAsAlly(Entity entity) {
        return this.isAlliedTo(entity.getTeam());
    }

    public boolean isAlliedTo(@Nullable Team team) {
        return this.getTeam() != null && this.getTeam().isAlliedTo(team);
    }

    public void setInvisible(boolean invisible) {
        if (!this.persistentInvisibility) {
            this.setSharedFlag(5, invisible);
        }
    }

    public boolean getSharedFlag(int flag) {
        return ((Byte)this.entityData.get(DATA_SHARED_FLAGS_ID) & 1 << flag) != 0;
    }

    public void setSharedFlag(int flag, boolean set) {
        byte b = (Byte)this.entityData.get(DATA_SHARED_FLAGS_ID);
        if (set) {
            this.entityData.set(DATA_SHARED_FLAGS_ID, (byte)(b | 1 << flag));
        } else {
            this.entityData.set(DATA_SHARED_FLAGS_ID, (byte)(b & ~(1 << flag)));
        }
    }

    public int getMaxAirSupply() {
        return this.maxAirTicks;
    }

    public int getAirSupply() {
        return (Integer)this.entityData.get(DATA_AIR_SUPPLY_ID);
    }

    public void setAirSupply(int airSupply) {
        EntityAirChangeEvent event = new EntityAirChangeEvent(this.getBukkitEntity(), airSupply);
        if (this.valid) {
            event.getEntity().getServer().getPluginManager().callEvent(event);
        }

        if (event.isCancelled() && this.getAirSupply() != airSupply) {
            this.entityData.markDirty(DATA_AIR_SUPPLY_ID);
        } else {
            this.entityData.set(DATA_AIR_SUPPLY_ID, event.getAmount());
        }
    }

    public void clearFreeze() {
        if (!this.freezeLocked) {
            this.setTicksFrozen(0);
        }
    }

    public int getTicksFrozen() {
        return (Integer)this.entityData.get(DATA_TICKS_FROZEN);
    }

    public void setTicksFrozen(int ticksFrozen) {
        this.entityData.set(DATA_TICKS_FROZEN, ticksFrozen);
    }

    public float getPercentFrozen() {
        int ticksRequiredToFreeze = this.getTicksRequiredToFreeze();
        return (float)Math.min(this.getTicksFrozen(), ticksRequiredToFreeze) / ticksRequiredToFreeze;
    }

    public boolean isFullyFrozen() {
        return this.getTicksFrozen() >= this.getTicksRequiredToFreeze();
    }

    public int getTicksRequiredToFreeze() {
        return 140;
    }

    public void thunderHit(ServerLevel level, LightningBolt lightning) {
        this.setRemainingFireTicks(this.remainingFireTicks + 1);
        org.bukkit.entity.Entity thisBukkitEntity = this.getBukkitEntity();
        org.bukkit.entity.Entity stormBukkitEntity = lightning.getBukkitEntity();
        PluginManager pluginManager = Bukkit.getPluginManager();
        if (this.remainingFireTicks == 0) {
            EntityCombustByEntityEvent entityCombustEvent = new EntityCombustByEntityEvent(stormBukkitEntity, thisBukkitEntity, 8.0F);
            pluginManager.callEvent(entityCombustEvent);
            if (!entityCombustEvent.isCancelled()) {
                this.igniteForSeconds(entityCombustEvent.getDuration(), false);
            } else {
                this.setRemainingFireTicks(this.remainingFireTicks - 1);
            }
        }

        if (thisBukkitEntity instanceof Hanging) {
            HangingBreakByEntityEvent hangingEvent = new HangingBreakByEntityEvent((Hanging)thisBukkitEntity, stormBukkitEntity);
            pluginManager.callEvent(hangingEvent);
            if (hangingEvent.isCancelled()) {
                return;
            }
        }

        if (!this.fireImmune()) {
            if (this.hurtServer(level, this.damageSources().lightningBolt().eventEntityDamager(lightning), 5.0F)) {
                ;
            }
        }
    }

    public void onAboveBubbleColumn(boolean downwards, BlockPos pos) {
        handleOnAboveBubbleColumn(this, downwards, pos);
    }

    protected static void handleOnAboveBubbleColumn(Entity entity, boolean downwards, BlockPos pos) {
        Vec3 deltaMovement = entity.getDeltaMovement();
        double max;
        if (downwards) {
            max = Math.max(-0.9, deltaMovement.y - 0.03);
        } else {
            max = Math.min(1.8, deltaMovement.y + 0.1);
        }

        entity.setDeltaMovement(deltaMovement.x, max, deltaMovement.z);
        sendBubbleColumnParticles(entity.level, pos);
    }

    protected static void sendBubbleColumnParticles(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            for (int i = 0; i < 2; i++) {
                serverLevel.sendParticles(
                    ParticleTypes.SPLASH, pos.getX() + level.random.nextDouble(), pos.getY() + 1, pos.getZ() + level.random.nextDouble(), 1, 0.0, 0.0, 0.0, 1.0
                );
                serverLevel.sendParticles(
                    ParticleTypes.BUBBLE,
                    pos.getX() + level.random.nextDouble(),
                    pos.getY() + 1,
                    pos.getZ() + level.random.nextDouble(),
                    1,
                    0.0,
                    0.01,
                    0.0,
                    0.2
                );
            }
        }
    }

    public void onInsideBubbleColumn(boolean downwards) {
        handleOnInsideBubbleColumn(this, downwards);
    }

    protected static void handleOnInsideBubbleColumn(Entity entity, boolean downwards) {
        Vec3 deltaMovement = entity.getDeltaMovement();
        double max;
        if (downwards) {
            max = Math.max(-0.3, deltaMovement.y - 0.03);
        } else {
            max = Math.min(0.7, deltaMovement.y + 0.06);
        }

        entity.setDeltaMovement(deltaMovement.x, max, deltaMovement.z);
        entity.resetFallDistance();
    }

    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource damageSource) {
        return true;
    }

    public void checkFallDistanceAccumulation() {
        if (this.getDeltaMovement().y() > -0.5 && this.fallDistance > 1.0) {
            this.fallDistance = 1.0;
        }
    }

    public void resetFallDistance() {
        this.fallDistance = 0.0;
    }

    protected void moveTowardsClosestSpace(double x, double y, double z) {
        BlockPos blockPos = BlockPos.containing(x, y, z);
        Vec3 vec3 = new Vec3(x - blockPos.getX(), y - blockPos.getY(), z - blockPos.getZ());
        MutableBlockPos mutableBlockPos = new MutableBlockPos();
        Direction direction = Direction.UP;
        double d = Double.MAX_VALUE;

        for (Direction direction1 : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP}) {
            mutableBlockPos.setWithOffset(blockPos, direction1);
            if (!this.level().getBlockState(mutableBlockPos).isCollisionShapeFullBlock(this.level(), mutableBlockPos)) {
                double d1 = vec3.get(direction1.getAxis());
                double d2 = direction1.getAxisDirection() == AxisDirection.POSITIVE ? 1.0 - d1 : d1;
                if (d2 < d) {
                    d = d2;
                    direction = direction1;
                }
            }
        }

        float f = this.random.nextFloat() * 0.2F + 0.1F;
        float f1 = direction.getAxisDirection().getStep();
        Vec3 vec31 = this.getDeltaMovement().scale(0.75);
        if (direction.getAxis() == Axis.X) {
            this.setDeltaMovement(f1 * f, vec31.y, vec31.z);
        } else if (direction.getAxis() == Axis.Y) {
            this.setDeltaMovement(vec31.x, f1 * f, vec31.z);
        } else if (direction.getAxis() == Axis.Z) {
            this.setDeltaMovement(vec31.x, vec31.y, f1 * f);
        }
    }

    public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {
        this.resetFallDistance();
        this.stuckSpeedMultiplier = motionMultiplier;
    }

    private static Component removeAction(Component name) {
        MutableComponent mutableComponent = name.plainCopy().setStyle(name.getStyle().withClickEvent(null));

        for (Component component : name.getSiblings()) {
            mutableComponent.append(removeAction(component));
        }

        return mutableComponent;
    }

    public Component getName() {
        Component customName = this.getCustomName();
        return customName != null ? removeAction(customName) : this.getTypeName();
    }

    protected Component getTypeName() {
        return this.type.getDescription();
    }

    public boolean is(Entity entity) {
        return this == entity;
    }

    public float getYHeadRot() {
        return 0.0F;
    }

    public void setYHeadRot(float yHeadRot) {
    }

    public void setYBodyRot(float yBodyRot) {
    }

    public boolean isAttackable() {
        return true;
    }

    public boolean skipAttackInteraction(Entity entity) {
        return false;
    }

    @Override
    public String toString() {
        String string = this.level() == null ? "~NULL~" : this.level().toString();
        return this.removalReason != null
            ? String.format(
                Locale.ROOT,
                "%s['%s'/%d, uuid='%s', l='%s', x=%.2f, y=%.2f, z=%.2f, cpos=%s, tl=%d, v=%b, removed=%s]",
                this.getClass().getSimpleName(),
                this.getPlainTextName(),
                this.id,
                this.uuid,
                string,
                this.getX(),
                this.getY(),
                this.getZ(),
                this.chunkPosition(),
                this.tickCount,
                this.valid,
                this.removalReason
            )
            : String.format(
                Locale.ROOT,
                "%s['%s'/%d, uuid='%s', l='%s', x=%.2f, y=%.2f, z=%.2f, cpos=%s, tl=%d, v=%b]",
                this.getClass().getSimpleName(),
                this.getPlainTextName(),
                this.id,
                this.uuid,
                string,
                this.getX(),
                this.getY(),
                this.getZ(),
                this.chunkPosition(),
                this.tickCount,
                this.valid
            );
    }

    public final boolean isInvulnerableToBase(DamageSource damageSource) {
        return this.isRemoved()
            || this.invulnerable && !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !damageSource.isCreativePlayer()
            || damageSource.is(DamageTypeTags.IS_FIRE) && this.fireImmune()
            || damageSource.is(DamageTypeTags.IS_FALL) && this.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE);
    }

    public boolean isInvulnerable() {
        return this.invulnerable;
    }

    public void setInvulnerable(boolean invulnerable) {
        this.invulnerable = invulnerable;
    }

    public void copyPosition(Entity entity) {
        this.snapTo(entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot());
    }

    public void restoreFrom(Entity entity) {
        CraftEntity bukkitEntity = entity.bukkitEntity;
        if (bukkitEntity != null) {
            bukkitEntity.setHandle(this);
            this.bukkitEntity = bukkitEntity;
        }

        ScopedCollector scopedCollector = new ScopedCollector(this.problemPath(), LOGGER);

        try {
            TagValueOutput tagValueOutput = TagValueOutput.createWithContext(scopedCollector, entity.registryAccess());
            entity.saveWithoutId(tagValueOutput);
            this.load(TagValueInput.create(scopedCollector, this.registryAccess(), tagValueOutput.buildResult()));
        } catch (Throwable var7) {
            try {
                scopedCollector.close();
            } catch (Throwable var6) {
                var7.addSuppressed(var6);
            }

            throw var7;
        }

        scopedCollector.close();
        this.portalCooldown = entity.portalCooldown;
        this.portalProcess = entity.portalProcess;
    }

    public @Nullable Entity teleport(TeleportTransition teleportTransition) {
        if ((!this.isAlive() || !this.valid) && teleportTransition.newLevel() != this.level) {
            LOGGER.warn(
                "Illegal Entity Teleport {} to {}:{}", new Object[]{this, teleportTransition.newLevel(), teleportTransition.position(), new Throwable()}
            );
            return null;
        } else if (this.level() instanceof ServerLevel serverLevel && !this.isRemoved()) {
            PositionMoveRotation absolutePosition = PositionMoveRotation.calculateAbsolute(
                PositionMoveRotation.of(this), PositionMoveRotation.of(teleportTransition), teleportTransition.relatives()
            );
            Vec3 velocity = absolutePosition.deltaMovement();
            Location to = CraftLocation.toBukkit(absolutePosition.position(), teleportTransition.newLevel(), absolutePosition.yRot(), absolutePosition.xRot());
            EntityTeleportEvent teleEvent;
            if (this.portalProcess != null
                && this.portalProcess.isSamePortal((EndGatewayBlock)Blocks.END_GATEWAY)
                && this.level.getBlockEntity(this.portalProcess.getEntryPosition()) instanceof TheEndGatewayBlockEntity theEndGatewayBlockEntity) {
                teleEvent = new EntityTeleportEndGatewayEvent(
                    this.getBukkitEntity(), this.getBukkitEntity().getLocation(), to, new CraftEndGateway(to.getWorld(), theEndGatewayBlockEntity)
                );
                teleEvent.callEvent();
            } else {
                teleEvent = CraftEventFactory.callEntityTeleportEvent(this, to);
            }

            if (!teleEvent.isCancelled() && teleEvent.getTo() != null) {
                if (!to.equals(teleEvent.getTo())) {
                    to = teleEvent.getTo();
                    teleportTransition = new TeleportTransition(
                        ((CraftWorld)to.getWorld()).getHandle(),
                        CraftLocation.toVec3(to),
                        Vec3.ZERO,
                        to.getYaw(),
                        to.getPitch(),
                        teleportTransition.missingRespawnBlock(),
                        teleportTransition.asPassenger(),
                        Set.of(),
                        teleportTransition.postTeleportTransition(),
                        teleportTransition.cause()
                    );
                    velocity = Vec3.ZERO;
                }

                if (this.portalProcess != null) {
                    org.bukkit.entity.Entity bukkitEntity = this.getBukkitEntity();
                    Vector before = bukkitEntity.getVelocity();
                    Vector after = CraftVector.toBukkit(velocity);
                    EntityPortalExitEvent event = new EntityPortalExitEvent(bukkitEntity, bukkitEntity.getLocation(), to.clone(), before, after);
                    event.callEvent();
                    if (event.isCancelled() || !to.equals(event.getTo()) || !after.equals(event.getAfter())) {
                        if (!event.isCancelled() && event.getTo() != null) {
                            to = event.getTo().clone();
                            velocity = CraftVector.toVec3(event.getAfter());
                        } else {
                            World toWorld = to.getWorld();
                            to = event.getFrom().clone();
                            to.setWorld(toWorld);
                            velocity = CraftVector.toVec3(event.getBefore());
                        }

                        teleportTransition = new TeleportTransition(
                            ((CraftWorld)to.getWorld()).getHandle(),
                            CraftLocation.toVec3(to),
                            velocity,
                            to.getYaw(),
                            to.getPitch(),
                            teleportTransition.missingRespawnBlock(),
                            teleportTransition.asPassenger(),
                            Set.of(),
                            teleportTransition.postTeleportTransition(),
                            teleportTransition.cause()
                        );
                    }
                }

                if (this.isRemoved()) {
                    return null;
                } else {
                    ServerLevel level = teleportTransition.newLevel();
                    boolean flag = level.dimension() != serverLevel.dimension();
                    if (!teleportTransition.asPassenger()) {
                        this.stopRiding();
                    }

                    return flag
                        ? this.teleportCrossDimension(serverLevel, level, teleportTransition)
                        : this.teleportSameDimension(serverLevel, teleportTransition);
                }
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    private Entity teleportSameDimension(ServerLevel level, TeleportTransition teleportTransition) {
        for (Entity entity : this.getPassengers()) {
            entity.teleport(this.calculatePassengerTransition(teleportTransition, entity));
        }

        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("teleportSameDimension");
        this.teleportSetPosition(PositionMoveRotation.of(teleportTransition), teleportTransition.relatives());
        if (!teleportTransition.asPassenger()) {
            this.sendTeleportTransitionToRidingPlayers(teleportTransition);
        }

        teleportTransition.postTeleportTransition().onTransition(this);
        profilerFiller.pop();
        return this;
    }

    private @Nullable Entity teleportCrossDimension(ServerLevel oldLevel, ServerLevel newLevel, TeleportTransition teleportTransition) {
        List<Entity> passengers = this.getPassengers();
        List<Entity> list = new ArrayList<>(passengers.size());
        this.ejectPassengers();

        for (Entity entity : passengers) {
            Entity entity1 = entity.teleport(this.calculatePassengerTransition(teleportTransition, entity));
            if (entity1 != null) {
                list.add(entity1);
            }
        }

        ProfilerFiller profilerFiller = Profiler.get();
        profilerFiller.push("teleportCrossDimension");
        Entity entityx = this.getType().create(newLevel, EntitySpawnReason.DIMENSION_TRAVEL);
        if (entityx == null) {
            profilerFiller.pop();
            return null;
        } else {
            if (this instanceof Leashable leashable) {
                leashable.dropLeash();
            }

            entityx.restoreFrom(this);
            this.removeAfterChangingDimensions();
            entityx.teleportSetPosition(PositionMoveRotation.of(this), PositionMoveRotation.of(teleportTransition), teleportTransition.relatives());
            if (this.inWorld) {
                newLevel.addDuringTeleport(entityx);
            }

            for (Entity entity2 : list) {
                entity2.startRiding(entityx, true, false);
            }

            newLevel.resetEmptyTime();
            teleportTransition.postTeleportTransition().onTransition(entityx);
            this.teleportSpectators(teleportTransition, oldLevel);
            profilerFiller.pop();
            return entityx;
        }
    }

    protected void teleportSpectators(TeleportTransition teleportTransition, ServerLevel oldLevel) {
        for (ServerPlayer serverPlayer : List.copyOf(oldLevel.players())) {
            if (serverPlayer.getCamera() == this) {
                serverPlayer.teleport(teleportTransition);
                serverPlayer.setCamera(null);
            }
        }
    }

    private TeleportTransition calculatePassengerTransition(TeleportTransition teleportTransition, Entity entity) {
        float f = teleportTransition.yRot() + (teleportTransition.relatives().contains(Relative.Y_ROT) ? 0.0F : entity.getYRot() - this.getYRot());
        float f1 = teleportTransition.xRot() + (teleportTransition.relatives().contains(Relative.X_ROT) ? 0.0F : entity.getXRot() - this.getXRot());
        Vec3 vec3 = entity.position().subtract(this.position());
        Vec3 vec31 = teleportTransition.position()
            .add(
                teleportTransition.relatives().contains(Relative.X) ? 0.0 : vec3.x(),
                teleportTransition.relatives().contains(Relative.Y) ? 0.0 : vec3.y(),
                teleportTransition.relatives().contains(Relative.Z) ? 0.0 : vec3.z()
            );
        return teleportTransition.withPosition(vec31).withRotation(f, f1).transitionAsPassenger();
    }

    private void sendTeleportTransitionToRidingPlayers(TeleportTransition teleportTransition) {
        Entity controllingPassenger = this.getControllingPassenger();

        for (Entity entity : this.getIndirectPassengers()) {
            if (entity instanceof ServerPlayer serverPlayer) {
                if (controllingPassenger != null && serverPlayer.getId() == controllingPassenger.getId()) {
                    serverPlayer.connection
                        .send(
                            ClientboundTeleportEntityPacket.teleport(
                                this.getId(), PositionMoveRotation.of(teleportTransition), teleportTransition.relatives(), this.onGround
                            )
                        );
                } else {
                    serverPlayer.connection
                        .send(ClientboundTeleportEntityPacket.teleport(this.getId(), PositionMoveRotation.of(this), Set.of(), this.onGround));
                }
            }
        }
    }

    public void teleportSetPosition(PositionMoveRotation positionMovementRotation, Set<Relative> relatives) {
        this.teleportSetPosition(PositionMoveRotation.of(this), positionMovementRotation, relatives);
    }

    public void teleportSetPosition(PositionMoveRotation currentPos, PositionMoveRotation afterPos, Set<Relative> relatives) {
        PositionMoveRotation positionMoveRotation = PositionMoveRotation.calculateAbsolute(currentPos, afterPos, relatives);
        this.setPosRaw(positionMoveRotation.position().x, positionMoveRotation.position().y, positionMoveRotation.position().z);
        this.setYRot(positionMoveRotation.yRot());
        this.setYHeadRot(positionMoveRotation.yRot());
        this.setXRot(positionMoveRotation.xRot());
        this.reapplyPosition();
        this.setOldPosAndRot();
        this.setDeltaMovement(positionMoveRotation.deltaMovement());
        this.clearMovementThisTick();
    }

    public void forceSetRotation(float yRot, boolean yRelative, float xRot, boolean xRelative) {
        Set<Relative> set = Relative.rotation(yRelative, xRelative);
        PositionMoveRotation positionMoveRotation = PositionMoveRotation.of(this);
        PositionMoveRotation positionMoveRotation1 = positionMoveRotation.withRotation(yRot, xRot);
        PositionMoveRotation positionMoveRotation2 = PositionMoveRotation.calculateAbsolute(positionMoveRotation, positionMoveRotation1, set);
        this.setYRot(positionMoveRotation2.yRot());
        this.setYHeadRot(positionMoveRotation2.yRot());
        this.setXRot(positionMoveRotation2.xRot());
        this.setOldRot();
    }

    public void placePortalTicket(BlockPos pos) {
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(pos), 3);
        }
    }

    protected void removeAfterChangingDimensions() {
        this.setRemoved(Entity.RemovalReason.CHANGED_DIMENSION, null);
        if (this instanceof Leashable leashable && leashable.isLeashed()) {
            EntityUnleashEvent event = new EntityUnleashEvent(this.getBukkitEntity(), UnleashReason.UNKNOWN, false);
            event.callEvent();
            if (!event.isDropLeash()) {
                leashable.removeLeash();
            } else {
                leashable.dropLeash();
            }
        }

        if (this instanceof WaypointTransmitter waypointTransmitter && this.level instanceof ServerLevel serverLevel) {
            serverLevel.getWaypointManager().untrackWaypoint(waypointTransmitter);
        }
    }

    public Vec3 getRelativePortalPosition(Axis axis, FoundRectangle portal) {
        return PortalShape.getRelativePosition(portal, axis, this.position(), this.getDimensions(this.getPose()));
    }

    public boolean canUsePortal(boolean allowPassengers) {
        return (allowPassengers || !this.isPassenger()) && this.isAlive();
    }

    public boolean canTeleport(Level fromLevel, Level toLevel) {
        if (this.isAlive() && this.valid) {
            if (fromLevel.dimension() == Level.END && toLevel.dimension() == Level.OVERWORLD) {
                for (Entity entity : this.getPassengers()) {
                    if (entity instanceof ServerPlayer serverPlayer && !serverPlayer.seenCredits) {
                        return false;
                    }
                }
            }

            return true;
        } else {
            return false;
        }
    }

    public float getBlockExplosionResistance(
        Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, FluidState fluidState, float explosionPower
    ) {
        return explosionPower;
    }

    public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float explosionPower) {
        return true;
    }

    public int getMaxFallDistance() {
        return 3;
    }

    public boolean isIgnoringBlockTriggers() {
        return false;
    }

    public void fillCrashReportCategory(CrashReportCategory category) {
        category.setDetail("Entity Type", () -> EntityType.getKey(this.getType()) + " (" + this.getClass().getCanonicalName() + ")");
        category.setDetail("Entity ID", this.id);
        category.setDetail("Entity Name", () -> this.getPlainTextName());
        category.setDetail("Entity's Exact location", String.format(Locale.ROOT, "%.2f, %.2f, %.2f", this.getX(), this.getY(), this.getZ()));
        category.setDetail(
            "Entity's Block location", CrashReportCategory.formatLocation(this.level(), Mth.floor(this.getX()), Mth.floor(this.getY()), Mth.floor(this.getZ()))
        );
        Vec3 deltaMovement = this.getDeltaMovement();
        category.setDetail("Entity's Momentum", String.format(Locale.ROOT, "%.2f, %.2f, %.2f", deltaMovement.x, deltaMovement.y, deltaMovement.z));
        category.setDetail("Entity's Passengers", () -> this.getPassengers().toString());
        category.setDetail("Entity's Vehicle", () -> String.valueOf(this.getVehicle()));
    }

    public boolean displayFireAnimation() {
        return this.isOnFire() && !this.isSpectator();
    }

    public void setUUID(UUID uuid) {
        this.uuid = uuid;
        this.stringUUID = this.uuid.toString();
    }

    public UUID getUUID() {
        return this.uuid;
    }

    public String getStringUUID() {
        return this.stringUUID;
    }

    public String getScoreboardName() {
        return this.stringUUID;
    }

    public boolean isPushedByFluid() {
        return true;
    }

    public static double getViewScale() {
        return viewScale;
    }

    public static void setViewScale(double renderDistWeight) {
        viewScale = renderDistWeight;
    }

    public Component getDisplayName() {
        return PlayerTeam.formatNameForTeam(this.getTeam(), this.getName())
            .withStyle(style -> style.withHoverEvent(this.createHoverEvent()).withInsertion(this.getStringUUID()));
    }

    public void setCustomName(@Nullable Component name) {
        this.entityData.set(DATA_CUSTOM_NAME, Optional.ofNullable(name));
    }

    public @Nullable Component getCustomName() {
        return (Component)((Optional)this.entityData.get(DATA_CUSTOM_NAME)).orElse(null);
    }

    public boolean hasCustomName() {
        return ((Optional)this.entityData.get(DATA_CUSTOM_NAME)).isPresent();
    }

    public void setCustomNameVisible(boolean visible) {
        this.entityData.set(DATA_CUSTOM_NAME_VISIBLE, visible);
    }

    public boolean isCustomNameVisible() {
        return (Boolean)this.entityData.get(DATA_CUSTOM_NAME_VISIBLE);
    }

    public final boolean teleportTo(ServerLevel level, double x, double y, double z, Set<Relative> relativeMovements, float yaw, float pitch, boolean setCamera) {
        return this.teleportTo(level, x, y, z, relativeMovements, yaw, pitch, setCamera, TeleportCause.UNKNOWN);
    }

    public boolean teleportTo(
        ServerLevel level, double x, double y, double z, Set<Relative> relativeMovements, float yaw, float pitch, boolean setCamera, TeleportCause cause
    ) {
        Entity entity = this.teleport(
            new TeleportTransition(level, new Vec3(x, y, z), Vec3.ZERO, yaw, pitch, relativeMovements, TeleportTransition.DO_NOTHING, cause)
        );
        return entity != null;
    }

    public void dismountTo(double x, double y, double z) {
        this.teleportTo(x, y, z);
    }

    public void teleportTo(double x, double y, double z) {
        if (this.level() instanceof ServerLevel) {
            this.snapTo(x, y, z, this.getYRot(), this.getXRot());
            this.teleportPassengers();
        }
    }

    public void teleportPassengers() {
        this.getSelfAndPassengers().forEach(entity -> {
            UnmodifiableIterator var1 = entity.passengers.iterator();

            while (var1.hasNext()) {
                Entity entity1 = (Entity)var1.next();
                entity.positionRider(entity1, Entity::snapTo);
            }
        });
    }

    public void teleportRelative(double dx, double dy, double dz) {
        this.teleportTo(this.getX() + dx, this.getY() + dy, this.getZ() + dz);
    }

    public boolean shouldShowName() {
        return this.isCustomNameVisible();
    }

    public void onSyncedDataUpdated(List<DataValue<?>> dataValues) {
    }

    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (DATA_POSE.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Deprecated
    protected void fixupDimensions() {
        Pose pose = this.getPose();
        EntityDimensions dimensions = this.getDimensions(pose);
        this.dimensions = dimensions;
        this.eyeHeight = dimensions.eyeHeight();
    }

    public void refreshDimensions() {
        EntityDimensions entityDimensions = this.dimensions;
        Pose pose = this.getPose();
        EntityDimensions dimensions = this.getDimensions(pose);
        this.dimensions = dimensions;
        this.eyeHeight = dimensions.eyeHeight();
        this.reapplyPosition();
        boolean flag = dimensions.width() <= 4.0F && dimensions.height() <= 4.0F;
        if (!this.level.isClientSide()
            && !this.firstTick
            && !this.noPhysics
            && flag
            && (dimensions.width() > entityDimensions.width() || dimensions.height() > entityDimensions.height())
            && !(this instanceof Player)) {
            this.fudgePositionAfterSizeChange(entityDimensions);
        }
    }

    public boolean fudgePositionAfterSizeChange(EntityDimensions dimensions) {
        EntityDimensions dimensions1 = this.getDimensions(this.getPose());
        Vec3 vec3 = this.position().add(0.0, dimensions.height() / 2.0, 0.0);
        double d = Math.max(0.0F, dimensions1.width() - dimensions.width()) + 1.0E-6;
        double d1 = Math.max(0.0F, dimensions1.height() - dimensions.height()) + 1.0E-6;
        VoxelShape voxelShape = Shapes.create(AABB.ofSize(vec3, d, d1, d));
        Optional<Vec3> optional = this.level.findFreePosition(this, voxelShape, vec3, dimensions1.width(), dimensions1.height(), dimensions1.width());
        if (optional.isPresent()) {
            this.setPos(optional.get().add(0.0, -dimensions1.height() / 2.0, 0.0));
            return true;
        } else {
            if (dimensions1.width() > dimensions.width() && dimensions1.height() > dimensions.height()) {
                VoxelShape voxelShape1 = Shapes.create(AABB.ofSize(vec3, d, 1.0E-6, d));
                Optional<Vec3> optional1 = this.level.findFreePosition(this, voxelShape1, vec3, dimensions1.width(), dimensions.height(), dimensions1.width());
                if (optional1.isPresent()) {
                    this.setPos(optional1.get().add(0.0, -dimensions.height() / 2.0 + 1.0E-6, 0.0));
                    return true;
                }
            }

            return false;
        }
    }

    public Direction getDirection() {
        return Direction.fromYRot(this.getYRot());
    }

    public Direction getMotionDirection() {
        return this.getDirection();
    }

    protected HoverEvent createHoverEvent() {
        return new ShowEntity(new EntityTooltipInfo(this.getType(), this.getUUID(), this.getName()));
    }

    public boolean broadcastToPlayer(ServerPlayer player) {
        return true;
    }

    public final AABB getBoundingBox() {
        return this.bb;
    }

    public final void setBoundingBox(AABB bb) {
        double minX = bb.minX;
        double minY = bb.minY;
        double minZ = bb.minZ;
        double maxX = bb.maxX;
        double maxY = bb.maxY;
        double maxZ = bb.maxZ;
        double len = bb.maxX - bb.minX;
        if (len < 0.0) {
            maxX = minX;
        }

        if (len > 64.0) {
            maxX = minX + 64.0;
        }

        len = bb.maxY - bb.minY;
        if (len < 0.0) {
            maxY = minY;
        }

        if (len > 64.0) {
            maxY = minY + 64.0;
        }

        len = bb.maxZ - bb.minZ;
        if (len < 0.0) {
            maxZ = minZ;
        }

        if (len > 64.0) {
            maxZ = minZ + 64.0;
        }

        this.bb = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public final float getEyeHeight(Pose pose) {
        return this.getDimensions(pose).eyeHeight();
    }

    public final float getEyeHeight() {
        return this.eyeHeight;
    }

    public @Nullable SlotAccess getSlot(int slot) {
        return null;
    }

    public InteractionResult interactAt(Player player, Vec3 vec, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    public boolean ignoreExplosion(Explosion explosion) {
        return false;
    }

    public void startSeenByPlayer(ServerPlayer player) {
    }

    public void stopSeenByPlayer(ServerPlayer player) {
        if (PlayerUntrackEntityEvent.getHandlerList().getRegisteredListeners().length > 0) {
            new PlayerUntrackEntityEvent(player.getBukkitEntity(), this.getBukkitEntity()).callEvent();
        }
    }

    public float rotate(Rotation transformRotation) {
        float f = Mth.wrapDegrees(this.getYRot());

        return switch (transformRotation) {
            case CLOCKWISE_180 -> f + 180.0F;
            case COUNTERCLOCKWISE_90 -> f + 270.0F;
            case CLOCKWISE_90 -> f + 90.0F;
            default -> f;
        };
    }

    public float mirror(Mirror transformMirror) {
        float f = Mth.wrapDegrees(this.getYRot());

        return switch (transformMirror) {
            case FRONT_BACK -> -f;
            case LEFT_RIGHT -> 180.0F - f;
            default -> f;
        };
    }

    public ProjectileDeflection deflection(Projectile projectile) {
        return this.getType().is(EntityTypeTags.DEFLECTS_PROJECTILES) ? ProjectileDeflection.REVERSE : ProjectileDeflection.NONE;
    }

    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    public final boolean hasControllingPassenger() {
        return this.getControllingPassenger() != null;
    }

    public final List<Entity> getPassengers() {
        return this.passengers;
    }

    public @Nullable Entity getFirstPassenger() {
        return this.passengers.isEmpty() ? null : (Entity)this.passengers.get(0);
    }

    public boolean hasPassenger(Entity entity) {
        return this.passengers.contains(entity);
    }

    public boolean hasPassenger(Predicate<Entity> predicate) {
        UnmodifiableIterator var2 = this.passengers.iterator();

        while (var2.hasNext()) {
            Entity entity = (Entity)var2.next();
            if (predicate.test(entity)) {
                return true;
            }
        }

        return false;
    }

    private Stream<Entity> getIndirectPassengersStream() {
        return this.passengers.isEmpty() ? Stream.of() : this.passengers.stream().flatMap(Entity::getSelfAndPassengers);
    }

    public Stream<Entity> getSelfAndPassengers() {
        return this.passengers.isEmpty() ? Stream.of(this) : Stream.concat(Stream.of(this), this.getIndirectPassengersStream());
    }

    public Stream<Entity> getPassengersAndSelf() {
        return this.passengers.isEmpty() ? Stream.of(this) : Stream.concat(this.passengers.stream().flatMap(Entity::getPassengersAndSelf), Stream.of(this));
    }

    public Iterable<Entity> getIndirectPassengers() {
        List<Entity> ret = new ArrayList<>();
        if (this.passengers.isEmpty()) {
            return ret;
        } else {
            collectIndirectPassengers(ret, this.passengers);
            return ret;
        }
    }

    public int countPlayerPassengers() {
        return (int)this.getIndirectPassengersStream().filter(entity -> entity instanceof Player).count();
    }

    public boolean hasExactlyOnePlayerPassenger() {
        return this.passengers.isEmpty() ? false : this.countPlayerPassengers() == 1;
    }

    public Entity getRootVehicle() {
        Entity entity = this;

        while (entity.isPassenger()) {
            entity = entity.getVehicle();
        }

        return entity;
    }

    public boolean isPassengerOfSameVehicle(Entity entity) {
        return this.getRootVehicle() == entity.getRootVehicle();
    }

    public boolean hasIndirectPassenger(Entity entity) {
        if (!entity.isPassenger()) {
            return false;
        } else {
            Entity vehicle = entity.getVehicle();
            return vehicle == this || this.hasIndirectPassenger(vehicle);
        }
    }

    public final boolean isLocalInstanceAuthoritative() {
        return this.level.isClientSide() ? this.isLocalClientAuthoritative() : !this.isClientAuthoritative();
    }

    protected boolean isLocalClientAuthoritative() {
        LivingEntity controllingPassenger = this.getControllingPassenger();
        return controllingPassenger != null && controllingPassenger.isLocalClientAuthoritative();
    }

    public boolean isClientAuthoritative() {
        LivingEntity controllingPassenger = this.getControllingPassenger();
        return controllingPassenger != null && controllingPassenger.isClientAuthoritative();
    }

    public boolean canSimulateMovement() {
        return this.isLocalInstanceAuthoritative();
    }

    public boolean isEffectiveAi() {
        return this.isLocalInstanceAuthoritative();
    }

    protected static Vec3 getCollisionHorizontalEscapeVector(double vehicleWidth, double passengerWidth, float yRot) {
        double d = (vehicleWidth + passengerWidth + 1.0E-5F) / 2.0;
        float f = -Mth.sin(yRot * (float) (Math.PI / 180.0));
        float cos = Mth.cos(yRot * (float) (Math.PI / 180.0));
        float max = Math.max(Math.abs(f), Math.abs(cos));
        return new Vec3(f * d / max, 0.0, cos * d / max);
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return new Vec3(this.getX(), this.getBoundingBox().maxY, this.getZ());
    }

    public @Nullable Entity getVehicle() {
        return this.vehicle;
    }

    public @Nullable Entity getControlledVehicle() {
        return this.vehicle != null && this.vehicle.getControllingPassenger() == this ? this.vehicle : null;
    }

    public PushReaction getPistonPushReaction() {
        return PushReaction.NORMAL;
    }

    public SoundSource getSoundSource() {
        return SoundSource.NEUTRAL;
    }

    public int getFireImmuneTicks() {
        return 0;
    }

    public CommandSourceStack createCommandSourceStackForNameResolution(ServerLevel level) {
        return new CommandSourceStack(
            this.commandSource,
            this.position(),
            this.getRotationVector(),
            level,
            PermissionSet.NO_PERMISSIONS,
            this.getPlainTextName(),
            this.getDisplayName(),
            level.getServer(),
            this
        );
    }

    public void lookAt(Anchor anchor, Vec3 target) {
        Vec3 vec3 = anchor.apply(this);
        double d = target.x - vec3.x;
        double d1 = target.y - vec3.y;
        double d2 = target.z - vec3.z;
        double squareRoot = Math.sqrt(d * d + d2 * d2);
        this.setXRot(Mth.wrapDegrees((float)(-(Mth.atan2(d1, squareRoot) * 180.0 / (float) Math.PI))));
        this.setYRot(Mth.wrapDegrees((float)(Mth.atan2(d2, d) * 180.0 / (float) Math.PI) - 90.0F));
        this.setYHeadRot(this.getYRot());
        this.xRotO = this.getXRot();
        this.yRotO = this.getYRot();
    }

    public float getPreciseBodyRotation(float partialTick) {
        return Mth.lerp(partialTick, this.yRotO, this.yRot);
    }

    public boolean updateFluidHeightAndDoFluidPushing(TagKey<Fluid> fluid, double flowScale) {
        if (this.touchingUnloadedChunk()) {
            return false;
        } else {
            AABB boundingBox = this.getBoundingBox().deflate(0.001);
            Level world = this.level;
            int minSection = WorldUtil.getMinSection(world);
            int minBlockX = Mth.floor(boundingBox.minX);
            int minBlockY = Math.max(minSection << 4, Mth.floor(boundingBox.minY));
            int minBlockZ = Mth.floor(boundingBox.minZ);
            int maxBlockX = Mth.ceil(boundingBox.maxX) - 1;
            int maxBlockY = Math.min(WorldUtil.getMaxSection(world) << 4 | 15, Mth.ceil(boundingBox.maxY) - 1);
            int maxBlockZ = Mth.ceil(boundingBox.maxZ) - 1;
            boolean isPushable = this.isPushedByFluid();
            MutableBlockPos mutablePos = new MutableBlockPos();
            Vec3 pushVector = Vec3.ZERO;
            double totalPushes = 0.0;
            double maxHeightDiff = 0.0;
            boolean inFluid = false;
            int minChunkX = minBlockX >> 4;
            int maxChunkX = maxBlockX >> 4;
            int minChunkZ = minBlockZ >> 4;
            int maxChunkZ = maxBlockZ >> 4;
            ChunkSource chunkSource = world.getChunkSource();
            int chunkLenX = maxChunkX - minChunkX + 1;
            int chunkOffset = -(minChunkX + chunkLenX * minChunkZ);
            LevelChunkSection[][] sections = new LevelChunkSection[chunkLenX * (maxChunkZ - minChunkZ + 1)][];

            for (int currChunkZ = minChunkZ; currChunkZ <= maxChunkZ; currChunkZ++) {
                for (int currChunkX = minChunkX; currChunkX <= maxChunkX; currChunkX++) {
                    sections[currChunkX + chunkLenX * currChunkZ + chunkOffset] = chunkSource.getChunk(currChunkX, currChunkZ, ChunkStatus.FULL, false)
                        .getSections();
                }
            }

            for (int currX = minBlockX; currX <= maxBlockX; currX++) {
                for (int currY = minBlockY; currY <= maxBlockY; currY++) {
                    for (int currZ = minBlockZ; currZ <= maxBlockZ; currZ++) {
                        FluidState fluidState = ((BlockState)sections[(currX >> 4) + chunkLenX * (currZ >> 4) + chunkOffset][(currY >> 4) - minSection]
                                .states
                                .get(currX & 15 | (currZ & 15) << 4 | (currY & 15) << 8))
                            .getFluidState();
                        if (!fluidState.isEmpty() && fluidState.is(fluid)) {
                            mutablePos.set(currX, currY, currZ);
                            if (fluid == FluidTags.LAVA) {
                                this.lastLavaContact = mutablePos.immutable();
                            }

                            double height = currY + fluidState.getHeight(world, mutablePos);
                            double diff = height - boundingBox.minY;
                            if (!(diff < 0.0)) {
                                inFluid = true;
                                maxHeightDiff = Math.max(maxHeightDiff, diff);
                                if (isPushable) {
                                    totalPushes++;
                                    Vec3 flow = fluidState.getFlow(world, mutablePos);
                                    if (maxHeightDiff < 0.4) {
                                        pushVector = pushVector.add(flow.scale(maxHeightDiff));
                                    } else {
                                        pushVector = pushVector.add(flow);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            this.fluidHeight.put(fluid, maxHeightDiff);
            if (pushVector == Vec3.ZERO) {
                return inFluid;
            } else {
                pushVector = pushVector.scale(1.0 / totalPushes);
                Vec3 currMovement = this.getDeltaMovement();
                if (!(this instanceof Player)) {
                    pushVector = pushVector.normalize();
                }

                pushVector = pushVector.scale(flowScale);
                if (Math.abs(currMovement.x) < 0.003 && Math.abs(currMovement.z) < 0.003 && pushVector.length() < 0.0045000000000000005) {
                    pushVector = pushVector.normalize().scale(0.0045000000000000005);
                }

                this.setDeltaMovement(currMovement.add(pushVector));
                return true;
            }
        }
    }

    public boolean touchingUnloadedChunk() {
        AABB aabb = this.getBoundingBox().inflate(1.0);
        int floor = Mth.floor(aabb.minX);
        int ceil = Mth.ceil(aabb.maxX);
        int floor1 = Mth.floor(aabb.minZ);
        int ceil1 = Mth.ceil(aabb.maxZ);
        return !this.level().hasChunksAt(floor, floor1, ceil, ceil1);
    }

    public double getFluidHeight(TagKey<Fluid> fluidTag) {
        return this.fluidHeight.getDouble(fluidTag);
    }

    public double getFluidJumpThreshold() {
        return this.getEyeHeight() < 0.4 ? 0.0 : 0.4;
    }

    public final float getBbWidth() {
        return this.dimensions.width();
    }

    public final float getBbHeight() {
        return this.dimensions.height();
    }

    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return new ClientboundAddEntityPacket(this, entity);
    }

    public EntityDimensions getDimensions(Pose pose) {
        return this.type.getDimensions();
    }

    public final EntityAttachments getAttachments() {
        return this.dimensions.attachments();
    }

    public Vec3 position() {
        return this.position;
    }

    public Vec3 trackingPosition() {
        return this.position();
    }

    public BlockPos blockPosition() {
        return this.blockPosition;
    }

    public BlockState getInBlockState() {
        if (this.inBlockState == null) {
            this.inBlockState = this.level().getBlockState(this.blockPosition());
        }

        return this.inBlockState;
    }

    public ChunkPos chunkPosition() {
        return this.chunkPosition;
    }

    public Vec3 getDeltaMovement() {
        return this.deltaMovement;
    }

    public void setDeltaMovement(Vec3 deltaMovement) {
        if (deltaMovement.isFinite()) {
            synchronized (this.posLock) {
                this.deltaMovement = deltaMovement;
            }
        }
    }

    public void addDeltaMovement(Vec3 addend) {
        if (addend.isFinite()) {
            this.setDeltaMovement(this.getDeltaMovement().add(addend));
        }
    }

    public void setDeltaMovement(double x, double y, double z) {
        this.setDeltaMovement(new Vec3(x, y, z));
    }

    public final int getBlockX() {
        return this.blockPosition.getX();
    }

    public final double getX() {
        return this.position.x;
    }

    public double getX(double scale) {
        return this.position.x + this.getBbWidth() * scale;
    }

    public double getRandomX(double scale) {
        return this.getX((2.0 * this.random.nextDouble() - 1.0) * scale);
    }

    public final int getBlockY() {
        return this.blockPosition.getY();
    }

    public final double getY() {
        return this.position.y;
    }

    public double getY(double scale) {
        return this.position.y + this.getBbHeight() * scale;
    }

    public double getRandomY() {
        return this.getY(this.random.nextDouble());
    }

    public double getEyeY() {
        return this.position.y + this.eyeHeight;
    }

    public final int getBlockZ() {
        return this.blockPosition.getZ();
    }

    public final double getZ() {
        return this.position.z;
    }

    public double getZ(double scale) {
        return this.position.z + this.getBbWidth() * scale;
    }

    public double getRandomZ(double scale) {
        return this.getZ((2.0 * this.random.nextDouble() - 1.0) * scale);
    }

    public static boolean checkPosition(Entity entity, double newX, double newY, double newZ) {
        if (Double.isFinite(newX) && Double.isFinite(newY) && Double.isFinite(newZ)) {
            return true;
        } else {
            String entityInfo;
            try {
                entityInfo = entity.toString();
            } catch (Exception var9) {
                entityInfo = "[Entity info unavailable] ";
            }

            LOGGER.error(
                "New entity position is invalid! Tried to set invalid position ({},{},{}) for entity {} located at {}, entity info: {}",
                new Object[]{newX, newY, newZ, entity.getClass().getName(), entity.position(), entityInfo, new Throwable()}
            );
            return false;
        }
    }

    public final void setPosRaw(double x, double y, double z) {
        this.setPosRaw(x, y, z, false);
    }

    public final void setPosRaw(double x, double y, double z, boolean forceBoundingBoxUpdate) {
        if (this.updatingSectionStatus) {
            LOGGER.error(
                "Refusing to update position for entity " + this + " to position " + new Vec3(x, y, z) + " since it is processing a section status update",
                new Throwable()
            );
        } else if (checkPosition(this, x, y, z)) {
            if (this.position.x != x || this.position.y != y || this.position.z != z) {
                synchronized (this.posLock) {
                    this.position = new Vec3(x, y, z);
                }

                int floor = Mth.floor(x);
                int floor1 = Mth.floor(y);
                int floor2 = Mth.floor(z);
                if (floor != this.blockPosition.getX() || floor1 != this.blockPosition.getY() || floor2 != this.blockPosition.getZ()) {
                    this.blockPosition = new BlockPos(floor, floor1, floor2);
                    this.inBlockState = null;
                    if (SectionPos.blockToSectionCoord(floor) != this.chunkPosition.x || SectionPos.blockToSectionCoord(floor2) != this.chunkPosition.z) {
                        this.chunkPosition = new ChunkPos(this.blockPosition);
                    }
                }

                this.levelCallback.onMove();
                if (!this.firstTick && this.level instanceof ServerLevel serverLevel && !this.isRemoved()) {
                    if (this instanceof WaypointTransmitter waypointTransmitter && waypointTransmitter.isTransmittingWaypoint()) {
                        serverLevel.getWaypointManager().updateWaypoint(waypointTransmitter);
                    }

                    if (this instanceof ServerPlayer serverPlayer && serverPlayer.isReceivingWaypoints() && serverPlayer.connection != null) {
                        serverLevel.getWaypointManager().updatePlayer(serverPlayer);
                    }
                }

                if (this.getType().updateInterval() == Integer.MAX_VALUE) {
                    this.needsSync = true;
                }
            }

            if (!(this instanceof HangingEntity) && (forceBoundingBoxUpdate || this.position.x != x || this.position.y != y || this.position.z != z)) {
                this.setBoundingBox(this.makeBoundingBox());
            }
        }
    }

    public void checkDespawn() {
    }

    public Vec3[] getQuadLeashHolderOffsets() {
        return Leashable.createQuadLeashOffsets(this, 0.0, 0.5, 0.5, 0.0);
    }

    public boolean supportQuadLeashAsHolder() {
        return false;
    }

    public void notifyLeashHolder(Leashable leashHolder) {
    }

    public void notifyLeasheeRemoved(Leashable leashHolder) {
    }

    public Vec3 getRopeHoldPosition(float partialTick) {
        return this.getPosition(partialTick).add(0.0, this.eyeHeight * 0.7, 0.0);
    }

    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        int id = packet.getId();
        double x = packet.getX();
        double y = packet.getY();
        double z = packet.getZ();
        this.syncPacketPositionCodec(x, y, z);
        this.snapTo(x, y, z, packet.getYRot(), packet.getXRot());
        this.setId(id);
        this.setUUID(packet.getUUID());
        this.setDeltaMovement(packet.getMovement());
    }

    public @Nullable ItemStack getPickResult() {
        return null;
    }

    public void setIsInPowderSnow(boolean isInPowderSnow) {
        this.isInPowderSnow = isInPowderSnow;
    }

    public boolean canFreeze() {
        return !this.getType().is(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES);
    }

    public boolean isFreezing() {
        return this.getTicksFrozen() > 0;
    }

    public float getBukkitYaw() {
        return this.yRot;
    }

    public float getYRot() {
        return this.yRot;
    }

    public float getVisualRotationYInDegrees() {
        return this.getYRot();
    }

    public void setYRot(float yRot) {
        if (!Float.isFinite(yRot)) {
            Util.logAndPauseIfInIde("Invalid entity rotation: " + yRot + ", discarding.");
        } else {
            this.yRot = yRot;
        }
    }

    public float getXRot() {
        return this.xRot;
    }

    public void setXRot(float xRot) {
        if (!Float.isFinite(xRot)) {
            Util.logAndPauseIfInIde("Invalid entity rotation: " + xRot + ", discarding.");
        } else {
            this.xRot = Math.clamp(xRot % 360.0F, -90.0F, 90.0F);
        }
    }

    public boolean canSprint() {
        return false;
    }

    public float maxUpStep() {
        return 0.0F;
    }

    public void onExplosionHit(@Nullable Entity entity) {
    }

    public final boolean isRemoved() {
        return this.removalReason != null;
    }

    public Entity.@Nullable RemovalReason getRemovalReason() {
        return this.removalReason;
    }

    public final void setRemoved(Entity.RemovalReason removalReason, @Nullable Cause cause) {
        if (!this.level.moonrise$getEntityLookup().canRemoveEntity(this)) {
            LOGGER.warn(
                "Entity " + this + " is currently prevented from being removed from the world since it is processing section status updates", new Throwable()
            );
        } else {
            CraftEventFactory.callEntityRemoveEvent(this, cause);
            boolean alreadyRemoved = this.removalReason != null;
            if (this.removalReason == null) {
                this.removalReason = removalReason;
            }

            if (this.removalReason.shouldDestroy()) {
                this.stopRiding();
            }

            if (this.removalReason != Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                this.getPassengers().forEach(Entity::stopRiding);
            }

            this.levelCallback.onRemove(removalReason);
            this.onRemoval(removalReason);
            if (!(this instanceof ServerPlayer) && removalReason != Entity.RemovalReason.CHANGED_DIMENSION && !alreadyRemoved) {
                this.retireScheduler();
            }
        }
    }

    public void unsetRemoved() {
        this.removalReason = null;
    }

    public final void retireScheduler() {
        this.getBukkitEntity().taskScheduler.retire();
    }

    public final void registerScheduler() {
        this.getBukkitEntity().taskScheduler.registerTo(MinecraftServer.getServer().entitySchedulerTickList);
    }

    public void setLevelCallback(EntityInLevelCallback levelCallback) {
        this.levelCallback = levelCallback;
    }

    public boolean shouldBeSaved() {
        return (this.removalReason == null || this.removalReason.shouldSave())
            && !this.isPassenger()
            && (!this.isVehicle() || !this.moonrise$hasAnyPlayerPassengers());
    }

    public boolean isAlwaysTicking() {
        return false;
    }

    public boolean mayInteract(ServerLevel level, BlockPos pos) {
        return true;
    }

    public boolean isFlyingVehicle() {
        return false;
    }

    public Level level() {
        return this.level;
    }

    public void setLevel(Level level) {
        this.level = level;
    }

    public DamageSources damageSources() {
        return this.level().damageSources();
    }

    public RegistryAccess registryAccess() {
        return this.level().registryAccess();
    }

    protected void lerpPositionAndRotationStep(int steps, double targetX, double targetY, double targetZ, double targetYRot, double targetXRot) {
        double d = 1.0 / steps;
        double d1 = Mth.lerp(d, this.getX(), targetX);
        double d2 = Mth.lerp(d, this.getY(), targetY);
        double d3 = Mth.lerp(d, this.getZ(), targetZ);
        float f = (float)Mth.rotLerp(d, this.getYRot(), targetYRot);
        float f1 = (float)Mth.lerp(d, this.getXRot(), targetXRot);
        this.setPos(d1, d2, d3);
        this.setRot(f, f1);
    }

    public RandomSource getRandom() {
        return this.random;
    }

    public Vec3 getKnownMovement() {
        return this.getControllingPassenger() instanceof Player player && this.isAlive() ? player.getKnownMovement() : this.getDeltaMovement();
    }

    public Vec3 getKnownSpeed() {
        return this.getControllingPassenger() instanceof Player player && this.isAlive() ? player.getKnownSpeed() : this.lastKnownSpeed;
    }

    public @Nullable ItemStack getWeaponItem() {
        return null;
    }

    public Optional<ResourceKey<LootTable>> getLootTable() {
        return this.type.getDefaultLootTable();
    }

    protected void applyImplicitComponents(DataComponentGetter componentGetter) {
        this.applyImplicitComponentIfPresent(componentGetter, DataComponents.CUSTOM_NAME);
        this.applyImplicitComponentIfPresent(componentGetter, DataComponents.CUSTOM_DATA);
    }

    public final void applyComponentsFromItemStack(ItemStack stack) {
        this.applyImplicitComponents(stack.getComponents());
    }

    public <T> @Nullable T get(DataComponentType<? extends T> component) {
        if (component == DataComponents.CUSTOM_NAME) {
            return castComponentValue((DataComponentType<T>)component, this.getCustomName());
        } else {
            return component == DataComponents.CUSTOM_DATA ? castComponentValue((DataComponentType<T>)component, this.customData) : null;
        }
    }

    @Contract("_,!null->!null;_,_->_")
    protected static <T> @Nullable T castComponentValue(DataComponentType<T> component, @Nullable Object value) {
        return (T)value;
    }

    public <T> void setComponent(DataComponentType<T> component, T value) {
        this.applyImplicitComponent(component, value);
    }

    protected <T> boolean applyImplicitComponent(DataComponentType<T> component, T value) {
        if (component == DataComponents.CUSTOM_NAME) {
            this.setCustomName(castComponentValue(DataComponents.CUSTOM_NAME, value));
            return true;
        } else if (component == DataComponents.CUSTOM_DATA) {
            this.customData = castComponentValue(DataComponents.CUSTOM_DATA, value);
            return true;
        } else {
            return false;
        }
    }

    protected <T> boolean applyImplicitComponentIfPresent(DataComponentGetter componentGetter, DataComponentType<T> component) {
        T object = (T)componentGetter.get(component);
        return object != null && this.applyImplicitComponent(component, object);
    }

    public PathElement problemPath() {
        return new Entity.EntityPathElement(this);
    }

    public void registerDebugValues(ServerLevel level, Registration registrar) {
    }

    public static int nextEntityId() {
        return ENTITY_COUNTER.incrementAndGet();
    }

    public boolean isTicking() {
        return ((ServerLevel)this.level()).isPositionEntityTicking(this.blockPosition());
    }

    public record DefaultDrop(net.minecraft.world.item.Item item, org.bukkit.inventory.ItemStack stack, @Nullable Consumer<ItemStack> dropConsumer) {
        public DefaultDrop(ItemStack stack, Consumer<ItemStack> dropConsumer) {
            this(stack.getItem(), CraftItemStack.asCraftMirror(stack), dropConsumer);
        }

        public void runConsumer(Consumer<org.bukkit.inventory.ItemStack> fallback) {
            if (this.dropConsumer != null && CraftItemType.bukkitToMinecraft(this.stack.getType()) == this.item) {
                this.dropConsumer.accept(CraftItemStack.asNMSCopy(this.stack));
            } else {
                fallback.accept(this.stack);
            }
        }
    }

    record EntityPathElement(Entity entity) implements PathElement {
        public String get() {
            return this.entity.toString();
        }
    }

    @FunctionalInterface
    public interface MoveFunction {
        void accept(Entity var1, double var2, double var4, double var6);
    }

    record Movement(Vec3 from, Vec3 to, Optional<Vec3> axisDependentOriginalMovement) {
        public Movement(Vec3 from, Vec3 to, Vec3 axisDependentOriginalMovement) {
            this(from, to, Optional.of(axisDependentOriginalMovement));
        }

        public Movement(Vec3 from, Vec3 to) {
            this(from, to, Optional.empty());
        }
    }

    public static enum MovementEmission {
        NONE(false, false),
        SOUNDS(true, false),
        EVENTS(false, true),
        ALL(true, true);

        final boolean sounds;
        final boolean events;

        private MovementEmission(final boolean sounds, final boolean events) {
            this.sounds = sounds;
            this.events = events;
        }

        public boolean emitsAnything() {
            return this.events || this.sounds;
        }

        public boolean emitsEvents() {
            return this.events;
        }

        public boolean emitsSounds() {
            return this.sounds;
        }
    }

    private static final class RandomRandomSource extends ThreadUnsafeRandom {
        private boolean locked = false;

        public RandomRandomSource() {
            this(RandomSupport.generateUniqueSeed());
        }

        public RandomRandomSource(long seed) {
            super(seed);
        }

        public synchronized void setSeed(long seed) {
            if (this.locked) {
                Entity.LOGGER.error("Ignoring setSeed on Entity.SHARED_RANDOM", new Throwable());
            } else {
                super.setSeed(seed);
                this.locked = true;
            }
        }
    }

    public static enum RemovalReason {
        KILLED(true, false),
        DISCARDED(true, false),
        UNLOADED_TO_CHUNK(false, true),
        UNLOADED_WITH_PLAYER(false, false),
        CHANGED_DIMENSION(false, false);

        private final boolean destroy;
        private final boolean save;

        private RemovalReason(final boolean destroy, final boolean save) {
            this.destroy = destroy;
            this.save = save;
        }

        public boolean shouldDestroy() {
            return this.destroy;
        }

        public boolean shouldSave() {
            return this.save;
        }
    }
}
