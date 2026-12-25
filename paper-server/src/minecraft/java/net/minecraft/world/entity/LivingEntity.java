package net.minecraft.world.entity;

import com.destroystokyo.paper.event.entity.EntityJumpEvent;
import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent;
import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent.SlotType;
import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Objects;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JavaOps;
import gg.pufferfish.pufferfish.PufferfishConfig;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.event.entity.EntityAttemptSpinAttackEvent;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import io.papermc.paper.event.entity.EntityMoveEvent;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent.EquipmentChange;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import it.unimi.dsi.fastutil.doubles.DoubleDoubleImmutablePair;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.ConcurrentModificationException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.util.TriState;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.waypoints.ServerWaypointManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.util.BlockUtil.FoundRectangle;
import net.minecraft.util.profiling.Profiler;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot.Type;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.Brain.Provider;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance.Packed;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.effects.EnchantmentLocationBasedEffect;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HoneyBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team.CollisionRule;
import net.minecraft.world.waypoints.WaypointTransmitter;
import net.minecraft.world.waypoints.Waypoint.Icon;
import net.minecraft.world.waypoints.WaypointTransmitter.Connection;
import net.minecraft.world.waypoints.WaypointTransmitter.EntityAzimuthConnection;
import net.minecraft.world.waypoints.WaypointTransmitter.EntityBlockConnection;
import net.minecraft.world.waypoints.WaypointTransmitter.EntityChunkConnection;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftEquipmentSlot;
import org.bukkit.craftbukkit.attribute.CraftAttributeMap;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Item;
import org.bukkit.entity.ExperienceOrb.SpawnReason;
import org.bukkit.event.entity.ArrowBodyCountChangeEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason;
import org.bukkit.event.entity.EntityPotionEffectEvent.Action;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public abstract class LivingEntity extends Entity implements Attackable, WaypointTransmitter {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TAG_ACTIVE_EFFECTS = "active_effects";
    public static final String TAG_ATTRIBUTES = "attributes";
    public static final String TAG_SLEEPING_POS = "sleeping_pos";
    public static final String TAG_EQUIPMENT = "equipment";
    public static final String TAG_BRAIN = "Brain";
    public static final String TAG_FALL_FLYING = "FallFlying";
    public static final String TAG_HURT_TIME = "HurtTime";
    public static final String TAG_DEATH_TIME = "DeathTime";
    public static final String TAG_HURT_BY_TIMESTAMP = "HurtByTimestamp";
    public static final String TAG_HEALTH = "Health";
    private static final Identifier SPEED_MODIFIER_POWDER_SNOW_ID = Identifier.withDefaultNamespace("powder_snow");
    private static final Identifier SPRINTING_MODIFIER_ID = Identifier.withDefaultNamespace("sprinting");
    private static final AttributeModifier SPEED_MODIFIER_SPRINTING = new AttributeModifier(SPRINTING_MODIFIER_ID, 0.3F, Operation.ADD_MULTIPLIED_TOTAL);
    public static final int EQUIPMENT_SLOT_OFFSET = 98;
    public static final int ARMOR_SLOT_OFFSET = 100;
    public static final int BODY_ARMOR_OFFSET = 105;
    public static final int SADDLE_OFFSET = 106;
    public static final int PLAYER_HURT_EXPERIENCE_TIME = 100;
    private static final int DAMAGE_SOURCE_TIMEOUT = 40;
    public static final double MIN_MOVEMENT_DISTANCE = 0.003;
    public static final double DEFAULT_BASE_GRAVITY = 0.08;
    public static final int DEATH_DURATION = 20;
    protected static final float INPUT_FRICTION = 0.98F;
    private static final int TICKS_PER_ELYTRA_FREE_FALL_EVENT = 10;
    private static final int FREE_FALL_EVENTS_PER_ELYTRA_BREAK = 2;
    public static final float BASE_JUMP_POWER = 0.42F;
    protected static final float DEFAULT_KNOCKBACK = 0.4F;
    protected static final int INVULNERABLE_DURATION = 20;
    private static final double MAX_LINE_OF_SIGHT_TEST_RANGE = 128.0;
    protected static final int LIVING_ENTITY_FLAG_IS_USING = 1;
    protected static final int LIVING_ENTITY_FLAG_OFF_HAND = 2;
    public static final int LIVING_ENTITY_FLAG_SPIN_ATTACK = 4;
    protected static final EntityDataAccessor<Byte> DATA_LIVING_ENTITY_FLAGS = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.BYTE);
    public static final EntityDataAccessor<Float> DATA_HEALTH_ID = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<List<ParticleOptions>> DATA_EFFECT_PARTICLES = SynchedEntityData.defineId(
        LivingEntity.class, EntityDataSerializers.PARTICLES
    );
    private static final EntityDataAccessor<Boolean> DATA_EFFECT_AMBIENCE_ID = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Integer> DATA_ARROW_COUNT_ID = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STINGER_COUNT_ID = SynchedEntityData.defineId(LivingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<BlockPos>> SLEEPING_POS_ID = SynchedEntityData.defineId(
        LivingEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS
    );
    private static final int PARTICLE_FREQUENCY_WHEN_INVISIBLE = 15;
    protected static final EntityDimensions SLEEPING_DIMENSIONS = EntityDimensions.fixed(0.2F, 0.2F).withEyeHeight(0.2F);
    public static final float EXTRA_RENDER_CULLING_SIZE_WITH_BIG_HAT = 0.5F;
    public static final float DEFAULT_BABY_SCALE = 0.5F;
    private static final float WATER_FLOAT_IMPULSE = 0.04F;
    public static final Predicate<LivingEntity> PLAYER_NOT_WEARING_DISGUISE_ITEM = var0 -> {
        if (var0 instanceof Player var1) {
            ItemStack var2 = var1.getItemBySlot(EquipmentSlot.HEAD);
            return !var2.is(ItemTags.GAZE_DISGUISE_EQUIPMENT);
        } else {
            return true;
        }
    };
    private static final Dynamic<?> EMPTY_BRAIN = new Dynamic(JavaOps.INSTANCE, Map.of("memories", Map.of()));
    private final AttributeMap attributes;
    public CombatTracker combatTracker = new CombatTracker(this);
    public final Map<Holder<MobEffect>, MobEffectInstance> activeEffects = Maps.newHashMap();
    private final Map<EquipmentSlot, ItemStack> lastEquipmentItems = Util.makeEnumMap(EquipmentSlot.class, var0 -> ItemStack.EMPTY);
    private boolean equipmentUpdatePending = true;
    public boolean swinging;
    private boolean discardFriction = false;
    public InteractionHand swingingArm;
    public int swingTime;
    public int removeArrowTime;
    public int removeStingerTime;
    public int hurtTime;
    public int hurtDuration;
    public int deathTime;
    public float oAttackAnim;
    public float attackAnim;
    protected int attackStrengthTicker;
    protected int itemSwapTicker;
    public final WalkAnimationState walkAnimation = new WalkAnimationState();
    public float yBodyRot;
    public float yBodyRotO;
    public float yHeadRot;
    public float yHeadRotO;
    public final ElytraAnimationState elytraAnimationState = new ElytraAnimationState(this);
    public @Nullable EntityReference<Player> lastHurtByPlayer;
    public int lastHurtByPlayerMemoryTime;
    protected boolean dead;
    protected int noActionTime;
    public float lastHurt;
    public boolean jumping;
    public float xxa;
    public float yya;
    public float zza;
    protected InterpolationHandler interpolation = new InterpolationHandler(this);
    protected double lerpYHeadRot;
    protected int lerpHeadSteps;
    public boolean effectsDirty = true;
    public @Nullable EntityReference<LivingEntity> lastHurtByMob;
    public int lastHurtByMobTimestamp;
    private @Nullable LivingEntity lastHurtMob;
    private int lastHurtMobTimestamp;
    private float speed;
    private int noJumpDelay;
    private float absorptionAmount;
    protected ItemStack useItem = ItemStack.EMPTY;
    public int useItemRemaining;
    protected int fallFlyTicks;
    private long lastKineticHitFeedbackTime = -2147483648L;
    private BlockPos lastPos;
    private Optional<BlockPos> lastClimbablePos = Optional.empty();
    private @Nullable DamageSource lastDamageSource;
    private long lastDamageStamp;
    protected int autoSpinAttackTicks;
    protected float autoSpinAttackDmg;
    protected @Nullable ItemStack autoSpinAttackItemStack;
    protected @Nullable Object2LongMap<Entity> recentKineticEnemies;
    private float swimAmount;
    private float swimAmountO;
    protected Brain<?> brain;
    protected boolean skipDropExperience;
    private final EnumMap<EquipmentSlot, Reference2ObjectMap<Enchantment, Set<EnchantmentLocationBasedEffect>>> activeLocationDependentEnchantments = new EnumMap<>(
        EquipmentSlot.class
    );
    protected final EntityEquipment equipment;
    private Icon locatorBarIcon = new Icon();
    public int expToDrop;
    public List<Entity.DefaultDrop> drops = new ArrayList<>();
    public final CraftAttributeMap craftAttributes;
    public boolean collides = true;
    public Set<UUID> collidableExemptions = new HashSet<>();
    public boolean bukkitPickUpLoot;
    public boolean silentDeath = false;
    public TriState frictionState = TriState.NOT_SET;
    public int invulnerableDuration = 20;
    private boolean isTickingEffects = false;
    private final List<LivingEntity.ProcessableEffect> effectsToProcess = Lists.newArrayList();
    protected boolean clearEquipmentSlots = true;
    protected Set<EquipmentSlot> clearedEquipmentSlots = new HashSet<>();
    protected long lastJumpTime = 0L;
    protected long eatStartTime;
    protected int totalEatTimeTicks;

    public CraftLivingEntity getBukkitLivingEntity() {
        return (CraftLivingEntity)super.getBukkitEntity();
    }

    protected LivingEntity(EntityType<? extends LivingEntity> var1, Level var2) {
        super(var1, var2);
        this.attributes = new AttributeMap(DefaultAttributes.getSupplier(var1));
        this.craftAttributes = new CraftAttributeMap(this.attributes);
        super.entityData.set(DATA_HEALTH_ID, this.getMaxHealth());
        this.equipment = this.createEquipment();
        super.blocksBuilding = true;
        this.reapplyPosition();
        this.setYRot(super.random.nextFloat() * (float) (Math.PI * 2));
        this.yHeadRot = this.getYRot();
        this.brain = this.makeBrain(EMPTY_BRAIN);
    }

    public @Nullable LivingEntity asLivingEntity() {
        return this;
    }

    @Contract(pure = true)
    protected EntityEquipment createEquipment() {
        return new EntityEquipment();
    }

    public Brain<?> getBrain() {
        return this.brain;
    }

    protected Provider<?> brainProvider() {
        return Brain.provider(ImmutableList.of(), ImmutableList.of());
    }

    protected Brain<?> makeBrain(Dynamic<?> var1) {
        return this.brainProvider().makeBrain(var1);
    }

    @Override
    public void kill(ServerLevel var1) {
        this.hurtServer(var1, this.damageSources().genericKill(), Float.MAX_VALUE);
    }

    public boolean canAttackType(EntityType<?> var1) {
        return true;
    }

    @Override
    protected void defineSynchedData(Builder var1) {
        var1.define(DATA_LIVING_ENTITY_FLAGS, (byte)0);
        var1.define(DATA_EFFECT_PARTICLES, List.of());
        var1.define(DATA_EFFECT_AMBIENCE_ID, false);
        var1.define(DATA_ARROW_COUNT_ID, 0);
        var1.define(DATA_STINGER_COUNT_ID, 0);
        var1.define(DATA_HEALTH_ID, 1.0F);
        var1.define(SLEEPING_POS_ID, Optional.empty());
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createLivingAttributes() {
        return AttributeSupplier.builder()
            .add(Attributes.MAX_HEALTH)
            .add(Attributes.KNOCKBACK_RESISTANCE)
            .add(Attributes.MOVEMENT_SPEED)
            .add(Attributes.ARMOR)
            .add(Attributes.ARMOR_TOUGHNESS)
            .add(Attributes.MAX_ABSORPTION)
            .add(Attributes.STEP_HEIGHT)
            .add(Attributes.SCALE)
            .add(Attributes.GRAVITY)
            .add(Attributes.SAFE_FALL_DISTANCE)
            .add(Attributes.FALL_DAMAGE_MULTIPLIER)
            .add(Attributes.JUMP_STRENGTH)
            .add(Attributes.OXYGEN_BONUS)
            .add(Attributes.BURNING_TIME)
            .add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE)
            .add(Attributes.WATER_MOVEMENT_EFFICIENCY)
            .add(Attributes.MOVEMENT_EFFICIENCY)
            .add(Attributes.ATTACK_KNOCKBACK)
            .add(Attributes.CAMERA_DISTANCE)
            .add(Attributes.WAYPOINT_TRANSMIT_RANGE);
    }

    public boolean canBreatheUnderwater() {
        return this.getType().is(EntityTypeTags.CAN_BREATHE_UNDER_WATER);
    }

    public float getSwimAmount(float var1) {
        return Mth.lerp(var1, this.swimAmountO, this.swimAmount);
    }

    public boolean hasLandedInLiquid() {
        return this.getDeltaMovement().y() < 1.0E-5F && this.isInLiquid();
    }

    protected boolean shouldTakeDrowningDamage() {
        return this.getAirSupply() <= -20;
    }

    @Override
    protected float getBlockSpeedFactor() {
        return Mth.lerp((float)this.getAttributeValue(Attributes.MOVEMENT_EFFICIENCY), super.getBlockSpeedFactor(), 1.0F);
    }

    public float getLuck() {
        return 0.0F;
    }

    protected void removeFrost() {
        AttributeInstance var1 = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (var1 != null && var1.getModifier(SPEED_MODIFIER_POWDER_SNOW_ID) != null) {
            var1.removeModifier(SPEED_MODIFIER_POWDER_SNOW_ID);
        }
    }

    protected void tryAddFrost() {
        if (!this.getBlockStateOnLegacy().isAir()) {
            int var1 = this.getTicksFrozen();
            if (var1 > 0) {
                AttributeInstance var2 = this.getAttribute(Attributes.MOVEMENT_SPEED);
                if (var2 == null) {
                    return;
                }

                float var3 = -0.05F * this.getPercentFrozen();
                var2.addTransientModifier(new AttributeModifier(SPEED_MODIFIER_POWDER_SNOW_ID, var3, Operation.ADD_VALUE));
            }
        }
    }

    protected void onChangedBlock(ServerLevel var1, BlockPos var2) {
        EnchantmentHelper.runLocationChangedEffects(var1, this);
    }

    public boolean isBaby() {
        return false;
    }

    public float getAgeScale() {
        return this.isBaby() ? 0.5F : 1.0F;
    }

    public final float getScale() {
        AttributeMap var1 = this.getAttributes();
        return var1 == null ? 1.0F : this.sanitizeScale((float)var1.getValue(Attributes.SCALE));
    }

    protected float sanitizeScale(float var1) {
        return var1;
    }

    public boolean isAffectedByFluids() {
        return true;
    }

    public boolean shouldDropExperience() {
        return !this.isBaby();
    }

    protected boolean shouldDropLoot(ServerLevel var1) {
        return !this.isBaby() && (Boolean)var1.getGameRules().get(GameRules.MOB_DROPS);
    }

    protected int decreaseAirSupply(int var1) {
        AttributeInstance var2 = this.getAttribute(Attributes.OXYGEN_BONUS);
        double var3;
        if (var2 != null) {
            var3 = var2.getValue();
        } else {
            var3 = 0.0;
        }

        return var3 > 0.0 && super.random.nextDouble() >= 1.0 / (var3 + 1.0) ? var1 : var1 - 1;
    }

    protected int increaseAirSupply(int var1) {
        return Math.min(var1 + 4, this.getMaxAirSupply());
    }

    public final int getExperienceReward(ServerLevel var1, @Nullable Entity var2) {
        return EnchantmentHelper.processMobExperience(var1, var2, this, this.getBaseExperienceReward(var1));
    }

    protected int getBaseExperienceReward(ServerLevel var1) {
        return 0;
    }

    protected boolean isAlwaysExperienceDropper() {
        return false;
    }

    public @Nullable LivingEntity getLastHurtByMob() {
        return EntityReference.getLivingEntity(this.lastHurtByMob, this.level());
    }

    public @Nullable Player getLastHurtByPlayer() {
        return EntityReference.getPlayer(this.lastHurtByPlayer, this.level());
    }

    public LivingEntity getLastAttacker() {
        return this.getLastHurtByMob();
    }

    public int getLastHurtByMobTimestamp() {
        return this.lastHurtByMobTimestamp;
    }

    public void setLastHurtByPlayer(Player var1, int var2) {
        this.setLastHurtByPlayer(EntityReference.of(var1), var2);
    }

    public void setLastHurtByPlayer(UUID var1, int var2) {
        this.setLastHurtByPlayer(EntityReference.of(var1), var2);
    }

    private void setLastHurtByPlayer(EntityReference<Player> var1, int var2) {
        this.lastHurtByPlayer = var1;
        this.lastHurtByPlayerMemoryTime = var2;
    }

    public void setLastHurtByMob(@Nullable LivingEntity var1) {
        this.lastHurtByMob = EntityReference.of(var1);
        this.lastHurtByMobTimestamp = super.tickCount;
    }

    public @Nullable LivingEntity getLastHurtMob() {
        return this.lastHurtMob;
    }

    public int getLastHurtMobTimestamp() {
        return this.lastHurtMobTimestamp;
    }

    public void setLastHurtMob(Entity var1) {
        if (var1 instanceof LivingEntity) {
            this.lastHurtMob = (LivingEntity)var1;
        } else {
            this.lastHurtMob = null;
        }

        this.lastHurtMobTimestamp = super.tickCount;
    }

    public int getNoActionTime() {
        return this.noActionTime;
    }

    public void setNoActionTime(int var1) {
        this.noActionTime = var1;
    }

    public boolean shouldDiscardFriction() {
        return !this.frictionState.toBooleanOrElse(!this.discardFriction);
    }

    public void setDiscardFriction(boolean var1) {
        this.discardFriction = var1;
    }

    protected boolean doesEmitEquipEvent(EquipmentSlot var1) {
        return true;
    }

    public void onEquipItem(EquipmentSlot var1, ItemStack var2, ItemStack var3) {
        this.onEquipItem(var1, var2, var3, false);
    }

    public void onEquipItem(EquipmentSlot var1, ItemStack var2, ItemStack var3, boolean var4) {
        this.equipmentUpdatePending = true;
        if (!this.level().isClientSide() && !this.isSpectator() && !ItemStack.isSameItemSameComponents(var2, var3) && !super.firstTick) {
            Equippable var5 = (Equippable)var3.get(DataComponents.EQUIPPABLE);
            if (!this.isSilent() && var5 != null && var1 == var5.slot() && !var4) {
                this.level()
                    .playSeededSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        this.getEquipSound(var1, var3, var5),
                        this.getSoundSource(),
                        1.0F,
                        1.0F,
                        super.random.nextLong()
                    );
            }

            if (this.doesEmitEquipEvent(var1)) {
                this.gameEvent(var5 != null ? GameEvent.EQUIP : GameEvent.UNEQUIP);
            }
        }
    }

    protected Holder<SoundEvent> getEquipSound(EquipmentSlot var1, ItemStack var2, Equippable var3) {
        return var3.equipSound();
    }

    @Override
    public void remove(Entity.RemovalReason var1, @Nullable Cause var2) {
        if ((var1 == Entity.RemovalReason.KILLED || var1 == Entity.RemovalReason.DISCARDED) && this.level() instanceof ServerLevel var3) {
            this.triggerOnDeathMobEffects(var3, var1);
        }

        super.remove(var1, var2);
        this.brain.clearMemories();
    }

    @Override
    public void onRemoval(Entity.RemovalReason var1) {
        super.onRemoval(var1);
        if (this.level() instanceof ServerLevel var2) {
            var2.getWaypointManager().untrackWaypoint(this);
        }
    }

    protected void triggerOnDeathMobEffects(ServerLevel var1, Entity.RemovalReason var2) {
        for (MobEffectInstance var4 : this.getActiveEffects()) {
            var4.onMobRemoved(var1, this, var2);
        }

        this.removeAllEffects(org.bukkit.event.entity.EntityPotionEffectEvent.Cause.DEATH);
        this.activeEffects.clear();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput var1) {
        if (this.frictionState != TriState.NOT_SET) {
            var1.putString("Paper.FrictionState", this.frictionState.toString());
        }

        var1.putFloat("Health", this.getHealth());
        var1.putShort("HurtTime", (short)this.hurtTime);
        var1.putInt("HurtByTimestamp", this.lastHurtByMobTimestamp);
        var1.putShort("DeathTime", (short)this.deathTime);
        var1.putFloat("AbsorptionAmount", this.getAbsorptionAmount());
        var1.store("attributes", Packed.LIST_CODEC, this.getAttributes().pack());
        if (!this.activeEffects.isEmpty()) {
            var1.store("active_effects", MobEffectInstance.CODEC.listOf(), List.copyOf(this.activeEffects.values()));
        }

        var1.putBoolean("FallFlying", this.isFallFlying());
        this.getSleepingPos().ifPresent(var1x -> var1.store("sleeping_pos", BlockPos.CODEC, var1x));
        DataResult<Dynamic<Tag>> var2 = this.brain.serializeStart(NbtOps.INSTANCE).map(var0 -> new Dynamic<>(NbtOps.INSTANCE, var0));
        var2.resultOrPartial(LOGGER::error).ifPresent(var1x -> var1.store("Brain", Codec.PASSTHROUGH, var1x));
        if (this.lastHurtByPlayer != null) {
            this.lastHurtByPlayer.store(var1, "last_hurt_by_player");
            var1.putInt("last_hurt_by_player_memory_time", this.lastHurtByPlayerMemoryTime);
        }

        if (this.lastHurtByMob != null) {
            this.lastHurtByMob.store(var1, "last_hurt_by_mob");
            var1.putInt("ticks_since_last_hurt_by_mob", super.tickCount - this.lastHurtByMobTimestamp);
        }

        if (!this.equipment.isEmpty()) {
            var1.store("equipment", EntityEquipment.CODEC, this.equipment);
        }

        if (this.locatorBarIcon.hasData()) {
            var1.store("locator_bar_icon", Icon.CODEC, this.locatorBarIcon);
        }
    }

    public final @Nullable ItemEntity drop(ItemStack var1, boolean var2, boolean var3) {
        return this.drop(var1, var2, var3, true, null);
    }

    public @Nullable ItemEntity drop(ItemStack var1, boolean var2, boolean var3, boolean var4, @Nullable Consumer<Item> var5) {
        if (var1.isEmpty()) {
            return null;
        } else if (this.level().isClientSide()) {
            this.swing(InteractionHand.MAIN_HAND);
            return null;
        } else {
            ItemEntity var6 = this.createItemStackToDrop(var1, var2, var3);
            if (var6 != null) {
                if (var5 != null) {
                    var5.accept((Item)var6.getBukkitEntity());
                }

                if (var4 && this.getBukkitEntity() instanceof org.bukkit.entity.Player var7) {
                    Item var11 = (Item)var6.getBukkitEntity();
                    PlayerDropItemEvent var9 = new PlayerDropItemEvent(var7, var11);
                    this.level().getCraftServer().getPluginManager().callEvent(var9);
                    if (var9.isCancelled()) {
                        org.bukkit.inventory.ItemStack var10 = var7.getInventory().getItemInMainHand();
                        if (var3 && var10.getAmount() == 0) {
                            var7.getInventory().setItemInMainHand(var11.getItemStack());
                        } else if (var3
                            && var10.isSimilar(var11.getItemStack())
                            && var10.getAmount() < var10.getMaxStackSize()
                            && var11.getItemStack().getAmount() == 1) {
                            var10.setAmount(var10.getAmount() + 1);
                            var7.getInventory().setItemInMainHand(var10);
                        } else {
                            var7.getInventory().addItem(new org.bukkit.inventory.ItemStack[]{var11.getItemStack()});
                        }

                        return null;
                    }
                }

                this.level().addFreshEntity(var6);
            }

            return var6;
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput var1) {
        float var2 = var1.getFloatOr("AbsorptionAmount", 0.0F);
        if (Float.isNaN(var2)) {
            var2 = 0.0F;
        }

        this.internalSetAbsorptionAmount(var2);
        var1.getString("Paper.FrictionState").ifPresent(var1x -> {
            try {
                this.frictionState = TriState.valueOf(var1x);
            } catch (Exception var3x) {
                LOGGER.error("Unknown friction state {} for {}", var1x, this);
            }
        });
        if (this.level() != null && !this.level().isClientSide()) {
            var1.read("attributes", Packed.LIST_CODEC).ifPresent(this.getAttributes()::apply);
        }

        List<MobEffectInstance> var3 = var1.read("active_effects", MobEffectInstance.CODEC.listOf()).orElse(List.of());
        this.activeEffects.clear();

        for (MobEffectInstance var5 : var3) {
            this.activeEffects.put(var5.getEffect(), var5);
            this.effectsDirty = true;
        }

        var1.read("Bukkit.MaxHealth", Codec.DOUBLE).ifPresent(var1x -> this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(var1x));
        this.setHealth(var1.getFloatOr("Health", this.getMaxHealth()));
        this.hurtTime = var1.getShortOr("HurtTime", (short)0);
        this.deathTime = var1.getShortOr("DeathTime", (short)0);
        this.lastHurtByMobTimestamp = var1.getIntOr("HurtByTimestamp", 0);
        var1.getString("Team").ifPresent(var1x -> {
            Scoreboard var2x = this.level().getScoreboard();
            PlayerTeam var3x = var2x.getPlayerTeam(var1x);
            if (!this.level().paperConfig().scoreboards.allowNonPlayerEntitiesOnScoreboards && !(this instanceof Player)) {
                var3x = null;
            }

            boolean var4 = var3x != null && var2x.addPlayerToTeam(this.getStringUUID(), var3x);
            if (!var4) {
                LOGGER.warn("Unable to add mob to team \"{}\" (that team probably doesn't exist)", var1x);
            }
        });
        this.setSharedFlag(7, var1.getBooleanOr("FallFlying", false));
        var1.read("sleeping_pos", BlockPos.CODEC).ifPresentOrElse(var1x -> {
            if (this.position().distanceToSqr(var1x.getX(), var1x.getY(), var1x.getZ()) < Mth.square(16)) {
                this.setSleepingPos(var1x);
                super.entityData.set(Entity.DATA_POSE, Pose.SLEEPING);
                if (!super.firstTick) {
                    this.setPosToBed(var1x);
                }
            }
        }, this::clearSleepingPos);
        var1.read("Brain", Codec.PASSTHROUGH).ifPresent(var1x -> this.brain = this.makeBrain((Dynamic<?>)var1x));
        this.lastHurtByPlayer = EntityReference.read(var1, "last_hurt_by_player");
        this.lastHurtByPlayerMemoryTime = var1.getIntOr("last_hurt_by_player_memory_time", 0);
        this.lastHurtByMob = EntityReference.read(var1, "last_hurt_by_mob");
        this.lastHurtByMobTimestamp = var1.getIntOr("ticks_since_last_hurt_by_mob", 0) + super.tickCount;
        this.equipment.setAll((EntityEquipment)var1.read("equipment", EntityEquipment.CODEC).orElseGet(EntityEquipment::new));
        this.equipmentUpdatePending = true;
        this.locatorBarIcon = (Icon)var1.read("locator_bar_icon", Icon.CODEC).orElseGet(Icon::new);
    }

    @Override
    public void updateDataBeforeSync() {
        super.updateDataBeforeSync();
        this.updateDirtyEffects();
    }

    protected void tickEffects() {
        if (this.level() instanceof ServerLevel var1) {
            Iterator var7 = this.activeEffects.keySet().iterator();
            this.isTickingEffects = true;

            try {
                while (var7.hasNext()) {
                    Holder var3 = (Holder)var7.next();
                    MobEffectInstance var4 = this.activeEffects.get(var3);
                    if (!var4.tickServer(var1, this, () -> this.onEffectUpdated(var4, true, null))) {
                        EntityPotionEffectEvent var5 = CraftEventFactory.callEntityPotionEffectChangeEvent(
                            this, var4, null, org.bukkit.event.entity.EntityPotionEffectEvent.Cause.EXPIRATION
                        );
                        if (!var5.isCancelled()) {
                            var7.remove();
                            this.onEffectsRemoved(List.of(var4));
                        }
                    } else if (var4.getDuration() % 600 == 0) {
                        this.onEffectUpdated(var4, false, null);
                    }
                }
            } catch (ConcurrentModificationException var6) {
            }

            this.isTickingEffects = false;

            for (LivingEntity.ProcessableEffect var13 : this.effectsToProcess) {
                if (var13.effect != null) {
                    this.addEffect(var13.effect, var13.cause);
                } else {
                    this.removeEffect(var13.type, var13.cause);
                }
            }

            this.effectsToProcess.clear();
        } else {
            for (MobEffectInstance var11 : this.activeEffects.values()) {
                var11.tickClient();
            }

            List var9 = (List)super.entityData.get(DATA_EFFECT_PARTICLES);
            if (!var9.isEmpty()) {
                boolean var12 = (Boolean)super.entityData.get(DATA_EFFECT_AMBIENCE_ID);
                int var14 = this.isInvisible() ? 15 : 4;
                int var15 = var12 ? 5 : 1;
                if (super.random.nextInt(var14 * var15) == 0) {
                    this.level()
                        .addParticle(
                            (ParticleOptions)Util.getRandom(var9, super.random), this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5), 1.0, 1.0, 1.0
                        );
                }
            }
        }
    }

    private void updateDirtyEffects() {
        if (this.effectsDirty) {
            this.updateInvisibilityStatus();
            this.updateGlowingStatus();
            this.effectsDirty = false;
        }
    }

    protected void updateInvisibilityStatus() {
        if (this.activeEffects.isEmpty()) {
            this.removeEffectParticles();
            this.setInvisible(false);
        } else {
            this.setInvisible(this.hasEffect(MobEffects.INVISIBILITY));
            this.updateSynchronizedMobEffectParticles();
        }
    }

    private void updateSynchronizedMobEffectParticles() {
        List var1 = this.activeEffects.values().stream().filter(MobEffectInstance::isVisible).map(MobEffectInstance::getParticleOptions).toList();
        super.entityData.set(DATA_EFFECT_PARTICLES, var1);
        super.entityData.set(DATA_EFFECT_AMBIENCE_ID, areAllEffectsAmbient(this.activeEffects.values()));
    }

    private void updateGlowingStatus() {
        boolean var1 = this.isCurrentlyGlowing();
        if (this.getSharedFlag(6) != var1) {
            this.setSharedFlag(6, var1);
        }
    }

    public double getVisibilityPercent(@Nullable Entity var1) {
        double var2 = 1.0;
        if (this.isDiscrete()) {
            var2 *= 0.8;
        }

        if (this.isInvisible()) {
            float var4 = this.getArmorCoverPercentage();
            if (var4 < 0.1F) {
                var4 = 0.1F;
            }

            var2 *= 0.7 * var4;
        }

        if (var1 != null) {
            ItemStack var6 = this.getItemBySlot(EquipmentSlot.HEAD);
            EntityType var5 = var1.getType();
            if (var5 == EntityType.SKELETON && var6.is(Items.SKELETON_SKULL)
                || var5 == EntityType.ZOMBIE && var6.is(Items.ZOMBIE_HEAD)
                || var5 == EntityType.PIGLIN && var6.is(Items.PIGLIN_HEAD)
                || var5 == EntityType.PIGLIN_BRUTE && var6.is(Items.PIGLIN_HEAD)
                || var5 == EntityType.CREEPER && var6.is(Items.CREEPER_HEAD)) {
                var2 *= 0.5;
            }
        }

        return var2;
    }

    public boolean canAttack(LivingEntity var1) {
        return (!(var1 instanceof Player) || this.level().getDifficulty() != Difficulty.PEACEFUL) && var1.canBeSeenAsEnemy();
    }

    public boolean canBeSeenAsEnemy() {
        return !this.isInvulnerable() && this.canBeSeenByAnyone();
    }

    public boolean canBeSeenByAnyone() {
        return !this.isSpectator() && this.isAlive();
    }

    public static boolean areAllEffectsAmbient(Collection<MobEffectInstance> var0) {
        for (MobEffectInstance var2 : var0) {
            if (var2.isVisible() && !var2.isAmbient()) {
                return false;
            }
        }

        return true;
    }

    protected void removeEffectParticles() {
        super.entityData.set(DATA_EFFECT_PARTICLES, List.of());
    }

    public boolean removeAllEffects() {
        return this.removeAllEffects(org.bukkit.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN);
    }

    public boolean removeAllEffects(org.bukkit.event.entity.EntityPotionEffectEvent.Cause var1) {
        if (this.level().isClientSide()) {
            return false;
        } else if (this.activeEffects.isEmpty()) {
            return false;
        } else {
            LinkedList var2 = new LinkedList();
            Iterator var3 = this.activeEffects.values().iterator();

            while (var3.hasNext()) {
                MobEffectInstance var4 = (MobEffectInstance)var3.next();
                EntityPotionEffectEvent var5 = CraftEventFactory.callEntityPotionEffectChangeEvent(this, var4, null, var1, Action.CLEARED);
                if (!var5.isCancelled()) {
                    var3.remove();
                    var2.add(var4);
                }
            }

            this.onEffectsRemoved(var2);
            return !var2.isEmpty();
        }
    }

    public Collection<MobEffectInstance> getActiveEffects() {
        return this.activeEffects.values();
    }

    public Map<Holder<MobEffect>, MobEffectInstance> getActiveEffectsMap() {
        return this.activeEffects;
    }

    public boolean hasEffect(Holder<MobEffect> var1) {
        return this.activeEffects.containsKey(var1);
    }

    public @Nullable MobEffectInstance getEffect(Holder<MobEffect> var1) {
        return this.activeEffects.get(var1);
    }

    public float getEffectBlendFactor(Holder<MobEffect> var1, float var2) {
        MobEffectInstance var3 = this.getEffect(var1);
        return var3 != null ? var3.getBlendFactor(this, var2) : 0.0F;
    }

    public final boolean addEffect(MobEffectInstance var1) {
        return this.addEffect(var1, (Entity)null);
    }

    public boolean addEffect(MobEffectInstance var1, org.bukkit.event.entity.EntityPotionEffectEvent.Cause var2) {
        return this.addEffect(var1, (Entity)null, var2);
    }

    public boolean addEffect(MobEffectInstance var1, @Nullable Entity var2) {
        return this.addEffect(var1, var2, org.bukkit.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN);
    }

    public boolean addEffect(MobEffectInstance var1, @Nullable Entity var2, org.bukkit.event.entity.EntityPotionEffectEvent.Cause var3) {
        return this.addEffect(var1, var2, var3, true);
    }

    public boolean addEffect(MobEffectInstance var1, @Nullable Entity var2, org.bukkit.event.entity.EntityPotionEffectEvent.Cause var3, boolean var4) {
        if (this.isTickingEffects) {
            this.effectsToProcess.add(new LivingEntity.ProcessableEffect(var1, var3));
            return true;
        } else if (!this.canBeAffected(var1)) {
            return false;
        } else {
            MobEffectInstance var5 = this.activeEffects.get(var1.getEffect());
            boolean var6 = false;
            boolean var7 = false;
            boolean var8 = false;
            if (var5 != null) {
                var7 = new MobEffectInstance(var5).update(var1);
                var8 = var5.getAmplifier() > var1.getAmplifier() && var5.isShorterDurationThan(var1);
            }

            if (var4) {
                EntityPotionEffectEvent var9 = CraftEventFactory.callEntityPotionEffectChangeEvent(this, var5, var1, var3, var7);
                var7 = var9.isOverride();
                if (var9.isCancelled()) {
                    return false;
                }
            }

            if (var5 == null) {
                this.activeEffects.put(var1.getEffect(), var1);
                this.onEffectAdded(var1, var2);
                var6 = true;
                var1.onEffectAdded(this);
            } else if (var7) {
                var5.update(var1);
                this.onEffectUpdated(var5, true, var2);
                var6 = true;
            } else if (var8) {
                if (var5.hiddenEffect == null) {
                    var5.hiddenEffect = new MobEffectInstance(var1);
                } else {
                    var5.hiddenEffect.update(var1);
                }
            }

            var1.onEffectStarted(this);
            return var6;
        }
    }

    public boolean canBeAffected(MobEffectInstance var1) {
        if (this.getType().is(EntityTypeTags.IMMUNE_TO_INFESTED)) {
            return !var1.is(MobEffects.INFESTED);
        } else {
            return this.getType().is(EntityTypeTags.IMMUNE_TO_OOZING)
                ? !var1.is(MobEffects.OOZING)
                : !this.getType().is(EntityTypeTags.IGNORES_POISON_AND_REGEN) || !var1.is(MobEffects.REGENERATION) && !var1.is(MobEffects.POISON);
        }
    }

    public void forceAddEffect(MobEffectInstance var1, @Nullable Entity var2) {
        if (this.canBeAffected(var1)) {
            MobEffectInstance var3 = this.activeEffects.put(var1.getEffect(), var1);
            if (var3 == null) {
                this.onEffectAdded(var1, var2);
            } else {
                var1.copyBlendState(var3);
                this.onEffectUpdated(var1, true, var2);
            }
        }
    }

    public boolean isInvertedHealAndHarm() {
        return this.getType().is(EntityTypeTags.INVERTED_HEALING_AND_HARM);
    }

    public final @Nullable MobEffectInstance removeEffectNoUpdate(Holder<MobEffect> var1) {
        return this.removeEffectNoUpdate(var1, org.bukkit.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN);
    }

    public @Nullable MobEffectInstance removeEffectNoUpdate(Holder<MobEffect> var1, org.bukkit.event.entity.EntityPotionEffectEvent.Cause var2) {
        if (this.isTickingEffects) {
            this.effectsToProcess.add(new LivingEntity.ProcessableEffect(var1, var2));
            return null;
        } else {
            MobEffectInstance var3 = this.activeEffects.get(var1);
            if (var3 == null) {
                return null;
            } else {
                EntityPotionEffectEvent var4 = CraftEventFactory.callEntityPotionEffectChangeEvent(this, var3, null, var2);
                return var4.isCancelled() ? null : this.activeEffects.remove(var1);
            }
        }
    }

    public boolean removeEffect(Holder<MobEffect> var1) {
        return this.removeEffect(var1, org.bukkit.event.entity.EntityPotionEffectEvent.Cause.UNKNOWN);
    }

    public boolean removeEffect(Holder<MobEffect> var1, org.bukkit.event.entity.EntityPotionEffectEvent.Cause var2) {
        MobEffectInstance var3 = this.removeEffectNoUpdate(var1, var2);
        if (var3 != null) {
            this.onEffectsRemoved(List.of(var3));
            return true;
        } else {
            return false;
        }
    }

    protected void onEffectAdded(MobEffectInstance var1, @Nullable Entity var2) {
        if (!this.level().isClientSide()) {
            this.effectsDirty = true;
            ((MobEffect)var1.getEffect().value()).addAttributeModifiers(this.getAttributes(), var1.getAmplifier());
            this.sendEffectToPassengers(var1);
        }
    }

    public void sendEffectToPassengers(MobEffectInstance var1) {
        for (Entity var3 : this.getPassengers()) {
            if (var3 instanceof ServerPlayer var4) {
                var4.connection.send(new ClientboundUpdateMobEffectPacket(this.getId(), var1, false));
            }
        }
    }

    protected void onEffectUpdated(MobEffectInstance var1, boolean var2, @Nullable Entity var3) {
        if (!this.level().isClientSide()) {
            this.effectsDirty = true;
            if (var2) {
                MobEffect var4 = (MobEffect)var1.getEffect().value();
                var4.removeAttributeModifiers(this.getAttributes());
                var4.addAttributeModifiers(this.getAttributes(), var1.getAmplifier());
                this.refreshDirtyAttributes();
            }

            this.sendEffectToPassengers(var1);
        }
    }

    protected void onEffectsRemoved(Collection<MobEffectInstance> var1) {
        if (!this.level().isClientSide()) {
            this.effectsDirty = true;

            for (MobEffectInstance var3 : var1) {
                ((MobEffect)var3.getEffect().value()).removeAttributeModifiers(this.getAttributes());

                for (Entity var5 : this.getPassengers()) {
                    if (var5 instanceof ServerPlayer var6) {
                        var6.connection.send(new ClientboundRemoveMobEffectPacket(this.getId(), var3.getEffect()));
                    }
                }
            }

            this.refreshDirtyAttributes();
        }
    }

    private void refreshDirtyAttributes() {
        Set<AttributeInstance> var1 = this.getAttributes().getAttributesToUpdate();

        for (AttributeInstance var3 : var1) {
            this.onAttributeUpdated(var3.getAttribute());
        }

        var1.clear();
    }

    protected void onAttributeUpdated(Holder<Attribute> var1) {
        if (var1.is(Attributes.MAX_HEALTH)) {
            float var3 = this.getMaxHealth();
            if (this.getHealth() > var3) {
                this.setHealth(var3);
            }
        } else if (var1.is(Attributes.MAX_ABSORPTION)) {
            float var4 = this.getMaxAbsorption();
            if (this.getAbsorptionAmount() > var4) {
                this.setAbsorptionAmount(var4);
            }
        } else if (var1.is(Attributes.SCALE)) {
            this.refreshDimensions();
        } else if (var1.is(Attributes.WAYPOINT_TRANSMIT_RANGE) && this.level() instanceof ServerLevel var2) {
            ServerWaypointManager var6 = var2.getWaypointManager();
            if (this.attributes.getValue(var1) > 0.0) {
                var6.trackWaypoint(this);
            } else {
                var6.untrackWaypoint(this);
            }
        }
    }

    public void heal(float var1) {
        this.heal(var1, RegainReason.CUSTOM);
    }

    public void heal(float var1, RegainReason var2) {
        this.heal(var1, var2, false);
    }

    public void heal(float var1, RegainReason var2, boolean var3) {
        float var4 = this.getHealth();
        if (var4 > 0.0F) {
            EntityRegainHealthEvent var5 = new EntityRegainHealthEvent(this.getBukkitEntity(), var1, var2, var3);
            if (super.valid) {
                this.level().getCraftServer().getPluginManager().callEvent(var5);
            }

            if (!var5.isCancelled()) {
                this.setHealth((float)(this.getHealth() + var5.getAmount()));
            }
        }
    }

    public float getHealth() {
        return this instanceof ServerPlayer var1 ? (float)var1.getBukkitEntity().getHealth() : (Float)super.entityData.get(DATA_HEALTH_ID);
    }

    public void setHealth(float var1) {
        if (Float.isNaN(var1)) {
            var1 = this.getMaxHealth();
            if (super.valid) {
                System.err.println("[NAN-HEALTH] " + this.getScoreboardName() + " had NaN health set");
            }
        }

        if (this instanceof ServerPlayer) {
            CraftPlayer var2 = ((ServerPlayer)this).getBukkitEntity();
            if (var1 < 0.0F) {
                var2.setRealHealth(0.0);
            } else if (var1 > var2.getMaxHealth()) {
                var2.setRealHealth(var2.getMaxHealth());
            } else {
                var2.setRealHealth(var1);
            }

            var2.updateScaledHealth(false);
        } else {
            super.entityData.set(DATA_HEALTH_ID, Mth.clamp(var1, 0.0F, this.getMaxHealth()));
        }
    }

    public boolean isDeadOrDying() {
        return this.getHealth() <= 0.0F;
    }

    public float applyItemBlocking(ServerLevel var1, DamageSource var2, float var3) {
        return this.applyItemBlocking(var1, var2, var3, false);
    }

    public float applyItemBlocking(ServerLevel var1, DamageSource var2, float var3, boolean var4) {
        if (var3 <= 0.0F) {
            return 0.0F;
        } else {
            ItemStack var5 = this.getItemBlockingWith();
            if (var5 == null) {
                return 0.0F;
            } else {
                BlocksAttacks var6 = (BlocksAttacks)var5.get(DataComponents.BLOCKS_ATTACKS);
                if (var6 != null && !var6.bypassedBy().<Boolean>map(var2::is).orElse(false)) {
                    if (var2.getDirectEntity() instanceof AbstractArrow var7 && var7.getPierceLevel() > 0) {
                        return 0.0F;
                    } else {
                        Vec3 var14 = var2.getSourcePosition();
                        double var9;
                        if (var14 != null) {
                            Vec3 var11 = this.calculateViewVector(0.0F, this.getYHeadRot());
                            Vec3 var12 = var14.subtract(this.position());
                            var12 = new Vec3(var12.x, 0.0, var12.z).normalize();
                            var9 = Math.acos(var12.dot(var11));
                        } else {
                            var9 = (float) Math.PI;
                        }

                        float var15 = var6.resolveBlockedDamage(var2, var3, var9);
                        if (!var4) {
                            var6.hurtBlockingItem(this.level(), var5, this, this.getUsedItemHand(), var15);
                            if (var15 > 0.0F
                                && !var2.is(DamageTypeTags.IS_PROJECTILE)
                                && var2.getDirectEntity() instanceof LivingEntity var17
                                && var17.distanceToSqr(this) <= Mth.square(200.0)) {
                                this.blockUsingItem(var1, var17);
                            }
                        }

                        return var15;
                    }
                } else {
                    return 0.0F;
                }
            }
        }
    }

    public void playSecondaryHurtSound(DamageSource var1) {
        if (var1.is(DamageTypes.THORNS)) {
            SoundSource var2 = this instanceof Player ? SoundSource.PLAYERS : SoundSource.HOSTILE;
            this.level().playSound(null, this.position().x, this.position().y, this.position().z, SoundEvents.THORNS_HIT, var2);
        }
    }

    protected void resolveMobResponsibleForDamage(DamageSource var1) {
        if (var1.getEntity() instanceof LivingEntity var2
            && !var1.is(DamageTypeTags.NO_ANGER)
            && (!var1.is(DamageTypes.WIND_CHARGE) || !this.getType().is(EntityTypeTags.NO_ANGER_FROM_WIND_CHARGE))) {
            this.setLastHurtByMob(var2);
        }
    }

    protected @Nullable Player resolvePlayerResponsibleForDamage(DamageSource var1) {
        Entity var2 = var1.getEntity();
        if (var2 instanceof Player var3) {
            this.setLastHurtByPlayer(var3, 100);
        } else if (var2 instanceof Wolf var4 && var4.isTame()) {
            if (var4.getOwnerReference() != null) {
                this.setLastHurtByPlayer(var4.getOwnerReference().getUUID(), 100);
            } else {
                this.lastHurtByPlayer = null;
                this.lastHurtByPlayerMemoryTime = 0;
            }
        }

        return EntityReference.getPlayer(this.lastHurtByPlayer, this.level());
    }

    private float computeAmountFromEntityDamageEvent(EntityDamageEvent var1) {
        float var2 = 0.0F;
        var2 += (float)var1.getDamage(DamageModifier.BASE);
        var2 += (float)var1.getDamage(DamageModifier.BLOCKING);
        var2 += (float)var1.getDamage(DamageModifier.FREEZING);
        return var2 + (float)var1.getDamage(DamageModifier.HARD_HAT);
    }

    protected void blockUsingItem(ServerLevel var1, LivingEntity var2) {
        var2.blockedByItem(this);
    }

    protected void blockedByItem(LivingEntity var1) {
        var1.knockback(0.5, var1.getX() - this.getX(), var1.getZ() - this.getZ(), this, io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.SHIELD_BLOCK);
    }

    private boolean checkTotemDeathProtection(DamageSource var1) {
        if (var1.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        } else {
            ItemStack var2 = null;
            DeathProtection var3 = null;
            InteractionHand var4 = null;
            ItemStack var5 = ItemStack.EMPTY;

            for (InteractionHand var9 : InteractionHand.values()) {
                var5 = this.getItemInHand(var9);
                var3 = (DeathProtection)var5.get(DataComponents.DEATH_PROTECTION);
                if (var3 != null) {
                    var4 = var9;
                    var2 = var5.copy();
                    break;
                }
            }

            org.bukkit.inventory.EquipmentSlot var10 = var4 != null ? CraftEquipmentSlot.getHand(var4) : null;
            EntityResurrectEvent var11 = new EntityResurrectEvent((org.bukkit.entity.LivingEntity)this.getBukkitEntity(), var10);
            var11.setCancelled(var2 == null);
            this.level().getCraftServer().getPluginManager().callEvent(var11);
            if (var11.isCancelled()) {
                var3 = null;
            } else {
                if (!var5.isEmpty() && var2 != null) {
                    var5.shrink(1);
                }

                if (var3 == null) {
                    var3 = DeathProtection.TOTEM_OF_UNDYING;
                }

                if (var2 != null && this instanceof ServerPlayer var12) {
                    var12.awardStat(Stats.ITEM_USED.get(var2.getItem()));
                    CriteriaTriggers.USED_TOTEM.trigger(var12, var2);
                    var2.causeUseVibration(this, GameEvent.ITEM_INTERACT_FINISH);
                }

                this.setHealth(1.0F);
                var3.applyEffects(var2, this);
                this.level().broadcastEntityEvent(this, (byte)35);
            }

            return var3 != null;
        }
    }

    public @Nullable DamageSource getLastDamageSource() {
        if (this.level().getGameTime() - this.lastDamageStamp > 40L) {
            this.lastDamageSource = null;
        }

        return this.lastDamageSource;
    }

    protected void playHurtSound(DamageSource var1) {
        this.makeSound(this.getHurtSound(var1));
    }

    public void makeSound(@Nullable SoundEvent var1) {
        if (var1 != null) {
            this.playSound(var1, this.getSoundVolume(), this.getVoicePitch());
        }
    }

    private void breakItem(ItemStack var1) {
        if (!var1.isEmpty()) {
            Holder var2 = (Holder)var1.get(DataComponents.BREAK_SOUND);
            if (var2 != null && !this.isSilent()) {
                this.level()
                    .playLocalSound(
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        (SoundEvent)var2.value(),
                        this.getSoundSource(),
                        0.8F,
                        0.8F + this.level().random.nextFloat() * 0.4F,
                        false
                    );
            }

            this.spawnItemParticles(var1, 5);
        }
    }

    public void die(DamageSource var1) {
        if (!this.isRemoved() && !this.dead) {
            Entity var2 = var1.getEntity();
            LivingEntity var3 = this.getKillCredit();
            this.dead = true;
            if (this.level() instanceof ServerLevel var4) {
                if (var2 instanceof Creeper var8) {
                    var8.killedEntity((ServerLevel)this.level(), this, var1);
                }

                EntityDeathEvent var9 = this.dropAllDeathLoot(var4, var1);
                if (var9 != null && var9.isCancelled()) {
                    this.dead = false;
                    this.setHealth((float)var9.getReviveHealth());
                    if (var2 instanceof Creeper var10 && var10.droppedSkulls) {
                        var10.droppedSkulls = false;
                    }
                } else {
                    if (this instanceof Mob) {
                        for (EquipmentSlot var7 : this.clearedEquipmentSlots) {
                            this.setItemSlot(var7, ItemStack.EMPTY);
                        }

                        this.clearedEquipmentSlots.clear();
                    }

                    if (this.isSleeping()) {
                        this.stopSleeping();
                    }

                    if (!this.level().isClientSide() && this.hasCustomName() && SpigotConfig.logNamedDeaths) {
                        LOGGER.info("Named entity {} died: {}", this, this.getCombatTracker().getDeathMessage().getString());
                    }

                    this.getCombatTracker().recheckStatus();
                    if (var2 != null) {
                        var2.killedEntity((ServerLevel)this.level(), this, var1);
                    }

                    this.gameEvent(GameEvent.ENTITY_DIE);
                }

                this.createWitherRose(var3);
            }

            if (this.dead) {
                this.level().broadcastEntityEvent(this, (byte)3);
                this.setPose(Pose.DYING);
            }
        }
    }

    protected void createWitherRose(@Nullable LivingEntity var1) {
        if (this.level() instanceof ServerLevel var2) {
            boolean var6 = false;
            if (this.dead && var1 instanceof WitherBoss) {
                if ((Boolean)var2.getGameRules().get(GameRules.MOB_GRIEFING)) {
                    BlockPos var4 = this.blockPosition();
                    BlockState var5 = Blocks.WITHER_ROSE.defaultBlockState();
                    if (this.level().getBlockState(var4).isAir() && var5.canSurvive(this.level(), var4)) {
                        var6 = CraftEventFactory.handleBlockFormEvent(this.level(), var4, var5, 3, this);
                    }
                }

                if (!var6) {
                    ItemEntity var7 = new ItemEntity(this.level(), this.getX(), this.getY(), this.getZ(), new ItemStack(Items.WITHER_ROSE));
                    EntityDropItemEvent var8 = new EntityDropItemEvent(this.getBukkitEntity(), (Item)var7.getBukkitEntity());
                    if (!var8.callEvent()) {
                        return;
                    }

                    this.level().addFreshEntity(var7);
                }
            }
        }
    }

    protected EntityDeathEvent dropAllDeathLoot(ServerLevel var1, DamageSource var2) {
        boolean var3 = this.lastHurtByPlayerMemoryTime > 0;
        this.dropEquipment(var1);
        if (this.shouldDropLoot(var1)) {
            this.dropFromLootTable(var1, var2, var3);
            boolean var4 = this.clearEquipmentSlots;
            this.clearEquipmentSlots = false;
            this.clearedEquipmentSlots.clear();
            this.dropCustomDeathLoot(var1, var2, var3);
            this.clearEquipmentSlots = var4;
        }

        EntityDeathEvent var5 = CraftEventFactory.callEntityDeathEvent(this, var2, this.drops, () -> {
            LivingEntity var2x = this.getKillCredit();
            if (var2x != null) {
                var2x.awardKillScore(this, var2);
            }
        });
        this.postDeathDropItems(var5);
        this.drops = new ArrayList<>();
        this.dropExperience(var1, var2.getEntity());
        return var5;
    }

    protected void dropEquipment(ServerLevel var1) {
    }

    protected void postDeathDropItems(EntityDeathEvent var1) {
    }

    public int getExpReward(ServerLevel var1, @Nullable Entity var2) {
        return this.wasExperienceConsumed()
                || !this.isAlwaysExperienceDropper()
                    && (this.lastHurtByPlayerMemoryTime <= 0 || !this.shouldDropExperience() || !var1.getGameRules().get(GameRules.MOB_DROPS))
            ? 0
            : this.getExperienceReward(var1, var2);
    }

    protected void dropExperience(ServerLevel var1, @Nullable Entity var2) {
        if (!(this instanceof EnderDragon)) {
            ExperienceOrb.awardWithDirection(
                var1,
                this.position(),
                Vec3.ZERO,
                this.expToDrop,
                this instanceof ServerPlayer ? SpawnReason.PLAYER_DEATH : SpawnReason.ENTITY_DEATH,
                var2,
                this
            );
            this.expToDrop = 0;
        }
    }

    protected void dropCustomDeathLoot(ServerLevel var1, DamageSource var2, boolean var3) {
    }

    public long getLootTableSeed() {
        return 0L;
    }

    protected float getKnockback(Entity var1, DamageSource var2) {
        float var3 = (float)this.getAttributeValue(Attributes.ATTACK_KNOCKBACK);
        return this.level() instanceof ServerLevel var4 ? EnchantmentHelper.modifyKnockback(var4, this.getWeaponItem(), var1, var2, var3) / 2.0F : var3 / 2.0F;
    }

    protected void dropFromLootTable(ServerLevel var1, DamageSource var2, boolean var3) {
        Optional var4 = this.getLootTable();
        if (!var4.isEmpty()) {
            this.dropFromLootTable(var1, var2, var3, (ResourceKey<LootTable>)var4.get());
        }
    }

    public void dropFromLootTable(ServerLevel var1, DamageSource var2, boolean var3, ResourceKey<LootTable> var4) {
        this.dropFromLootTable(var1, var2, var3, var4, var2x -> this.spawnAtLocation(var1, var2x));
    }

    public void dropFromLootTable(ServerLevel var1, DamageSource var2, boolean var3, ResourceKey<LootTable> var4, Consumer<ItemStack> var5) {
        LootTable var6 = var1.getServer().reloadableRegistries().getLootTable(var4);
        net.minecraft.world.level.storage.loot.LootParams.Builder var7 = new net.minecraft.world.level.storage.loot.LootParams.Builder(var1)
            .withParameter(LootContextParams.THIS_ENTITY, this)
            .withParameter(LootContextParams.ORIGIN, this.position())
            .withParameter(LootContextParams.DAMAGE_SOURCE, var2)
            .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, var2.getEntity())
            .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, var2.getDirectEntity());
        Player var8 = this.getLastHurtByPlayer();
        if (var3 && var8 != null) {
            var7 = var7.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, var8).withLuck(var8.getLuck());
        }

        LootParams var9 = var7.create(LootContextParamSets.ENTITY);
        var6.getRandomItems(var9, this.getLootTableSeed(), var5);
    }

    public boolean dropFromEntityInteractLootTable(
        ServerLevel var1, ResourceKey<LootTable> var2, @Nullable Entity var3, ItemStack var4, BiConsumer<ServerLevel, ItemStack> var5
    ) {
        return this.dropFromLootTable(
            var1,
            var2,
            var3x -> var3x.withParameter(LootContextParams.TARGET_ENTITY, this)
                .withOptionalParameter(LootContextParams.INTERACTING_ENTITY, var3)
                .withParameter(LootContextParams.TOOL, var4)
                .create(LootContextParamSets.ENTITY_INTERACT),
            var5
        );
    }

    public boolean dropFromGiftLootTable(ServerLevel var1, ResourceKey<LootTable> var2, BiConsumer<ServerLevel, ItemStack> var3) {
        return this.dropFromLootTable(
            var1,
            var2,
            var1x -> var1x.withParameter(LootContextParams.ORIGIN, this.position())
                .withParameter(LootContextParams.THIS_ENTITY, this)
                .create(LootContextParamSets.GIFT),
            var3
        );
    }

    protected void dropFromShearingLootTable(ServerLevel var1, ResourceKey<LootTable> var2, ItemStack var3, BiConsumer<ServerLevel, ItemStack> var4) {
        this.dropFromLootTable(
            var1,
            var2,
            var2x -> var2x.withParameter(LootContextParams.ORIGIN, this.position())
                .withParameter(LootContextParams.THIS_ENTITY, this)
                .withParameter(LootContextParams.TOOL, var3)
                .create(LootContextParamSets.SHEARING),
            var4
        );
    }

    protected boolean dropFromLootTable(
        ServerLevel var1,
        ResourceKey<LootTable> var2,
        Function<net.minecraft.world.level.storage.loot.LootParams.Builder, LootParams> var3,
        BiConsumer<ServerLevel, ItemStack> var4
    ) {
        LootTable var5 = var1.getServer().reloadableRegistries().getLootTable(var2);
        LootParams var6 = (LootParams)var3.apply(new net.minecraft.world.level.storage.loot.LootParams.Builder(var1));
        ObjectArrayList<ItemStack> var7 = var5.getRandomItems(var6);
        if (!var7.isEmpty()) {
            var7.forEach(var2x -> var4.accept(var1, var2x));
            return true;
        } else {
            return false;
        }
    }

    public void knockback(double var1, double var3, double var5) {
        this.knockback(var1, var3, var5, null, io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.UNKNOWN);
    }

    public void indicateDamage(double var1, double var3) {
    }

    public @Nullable SoundEvent getHurtSound(DamageSource var1) {
        return SoundEvents.GENERIC_HURT;
    }

    public @Nullable SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_DEATH;
    }

    public SoundEvent getFallDamageSound(int var1) {
        return var1 > 4 ? this.getFallSounds().big() : this.getFallSounds().small();
    }

    public void skipDropExperience() {
        this.skipDropExperience = true;
    }

    public boolean wasExperienceConsumed() {
        return this.skipDropExperience;
    }

    public float getHurtDir() {
        return 0.0F;
    }

    protected AABB getHitbox() {
        AABB var1 = this.getBoundingBox();
        Entity var2 = this.getVehicle();
        if (var2 != null) {
            Vec3 var3 = var2.getPassengerRidingPosition(this);
            return var1.setMinY(Math.max(var3.y, var1.minY));
        } else {
            return var1;
        }
    }

    public Map<Enchantment, Set<EnchantmentLocationBasedEffect>> activeLocationDependentEnchantments(EquipmentSlot var1) {
        return (Map<Enchantment, Set<EnchantmentLocationBasedEffect>>)this.activeLocationDependentEnchantments
            .computeIfAbsent(var1, var0 -> new Reference2ObjectArrayMap());
    }

    public void lungeForwardMaybe() {
        if (this.level() instanceof ServerLevel var1) {
            EnchantmentHelper.doLungeEffects(var1, this);
        }
    }

    public LivingEntity.Fallsounds getFallSounds() {
        return new LivingEntity.Fallsounds(SoundEvents.GENERIC_SMALL_FALL, SoundEvents.GENERIC_BIG_FALL);
    }

    public Optional<BlockPos> getLastClimbablePos() {
        return this.lastClimbablePos;
    }

    public boolean onClimbable() {
        if (this.isSpectator()) {
            return false;
        } else {
            BlockPos var1 = this.blockPosition();
            BlockState var2 = this.getInBlockState();
            if (this.isFallFlying() && var2.is(BlockTags.CAN_GLIDE_THROUGH)) {
                return false;
            } else if (var2.is(BlockTags.CLIMBABLE)) {
                this.lastClimbablePos = Optional.of(var1);
                return true;
            } else if (var2.getBlock() instanceof TrapDoorBlock && this.trapdoorUsableAsLadder(var1, var2)) {
                this.lastClimbablePos = Optional.of(var1);
                return true;
            } else {
                return false;
            }
        }
    }

    private boolean trapdoorUsableAsLadder(BlockPos var1, BlockState var2) {
        if (!(Boolean)var2.getValue(TrapDoorBlock.OPEN)) {
            return false;
        } else {
            BlockState var3 = this.level().getBlockState(var1.below());
            return var3.is(Blocks.LADDER) && var3.getValue(LadderBlock.FACING) == var2.getValue(HorizontalDirectionalBlock.FACING);
        }
    }

    @Override
    public boolean isAlive() {
        return !this.isRemoved() && this.getHealth() > 0.0F && !this.dead;
    }

    public boolean isLookingAtMe(LivingEntity var1, double var2, boolean var4, boolean var5, double... var6) {
        Vec3 var7 = var1.getViewVector(1.0F).normalize();

        for (double var11 : var6) {
            Vec3 var13 = new Vec3(this.getX() - var1.getX(), var11 - var1.getEyeY(), this.getZ() - var1.getZ());
            double var14 = var13.length();
            var13 = var13.normalize();
            double var16 = var7.dot(var13);
            if (var16 > 1.0 - var2 / (var4 ? var14 : 1.0) && var1.hasLineOfSight(this, var5 ? Block.VISUAL : Block.COLLIDER, Fluid.NONE, var11)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public int getMaxFallDistance() {
        return this.getComfortableFallDistance(0.0F);
    }

    protected final int getComfortableFallDistance(float var1) {
        return Mth.floor(var1 + 3.0F);
    }

    @Override
    public boolean causeFallDamage(double var1, float var3, DamageSource var4) {
        boolean var5 = super.causeFallDamage(var1, var3, var4);
        int var6 = this.calculateFallDamage(var1, var3);
        if (var6 > 0) {
            if (!this.hurtServer((ServerLevel)this.level(), var4, var6)) {
                return true;
            } else {
                this.playSound(this.getFallDamageSound(var6), 1.0F, 1.0F);
                this.playBlockFallSound();
                return true;
            }
        } else {
            return var5;
        }
    }

    protected int calculateFallDamage(double var1, float var3) {
        if (this.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) {
            return 0;
        } else {
            double var4 = this.calculateFallPower(var1);
            return Mth.floor(var4 * var3 * this.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER));
        }
    }

    private double calculateFallPower(double var1) {
        return var1 + 1.0E-6 - this.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
    }

    protected void playBlockFallSound() {
        if (!this.isSilent()) {
            int var1 = Mth.floor(this.getX());
            int var2 = Mth.floor(this.getY() - 0.2F);
            int var3 = Mth.floor(this.getZ());
            BlockState var4 = this.level().getBlockState(new BlockPos(var1, var2, var3));
            if (!var4.isAir()) {
                SoundType var5 = var4.getSoundType();
                this.playSound(var5.getFallSound(), var5.getVolume() * 0.5F, var5.getPitch() * 0.75F);
            }
        }
    }

    @Override
    public void animateHurt(float var1) {
        this.hurtDuration = 10;
        this.hurtTime = this.hurtDuration;
    }

    public int getArmorValue() {
        return Mth.floor(this.getAttributeValue(Attributes.ARMOR));
    }

    protected void hurtArmor(DamageSource var1, float var2) {
    }

    protected void hurtHelmet(DamageSource var1, float var2) {
    }

    protected void doHurtEquipment(DamageSource var1, float var2, EquipmentSlot... var3) {
        if (!(var2 <= 0.0F)) {
            int var4 = (int)Math.max(1.0F, var2 / 4.0F);

            for (EquipmentSlot var8 : var3) {
                ItemStack var9 = this.getItemBySlot(var8);
                Equippable var10 = (Equippable)var9.get(DataComponents.EQUIPPABLE);
                if (var10 != null && var10.damageOnHurt() && var9.isDamageableItem() && var9.canBeHurtBy(var1)) {
                    var9.hurtAndBreak(var4, this, var8);
                }
            }
        }
    }

    protected float getDamageAfterArmorAbsorb(DamageSource var1, float var2) {
        if (!var1.is(DamageTypeTags.BYPASSES_ARMOR)) {
            var2 = CombatRules.getDamageAfterAbsorb(this, var2, var1, this.getArmorValue(), (float)this.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        }

        return var2;
    }

    protected float getDamageAfterMagicAbsorb(DamageSource var1, float var2) {
        if (var1.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return var2;
        } else if (var2 <= 0.0F) {
            return 0.0F;
        } else if (var1.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
            return var2;
        } else {
            float var3;
            if (this.level() instanceof ServerLevel var4) {
                var3 = EnchantmentHelper.getDamageProtection(var4, this, var1);
            } else {
                var3 = 0.0F;
            }

            if (var3 > 0.0F) {
                var2 = CombatRules.getDamageAfterMagicAbsorb(var2, var3);
            }

            return var2;
        }
    }

    private EntityDamageEvent handleEntityDamage(DamageSource var1, float var2, float var3) {
        com.google.common.base.Function<Double, Double> var5 = var1x -> {
            if (var3 == 0.0F) {
                return 0.0;
            } else {
                return var1x.floatValue() < var3 ? 0.0 : (double)(-var3);
            }
        };
        float var6 = var5.apply((double)var2).floatValue();
        float var21 = var2 + var6;
        com.google.common.base.Function<Double, Double> var7 = var2x -> var1.is(DamageTypeTags.IS_FREEZING) && this.getType().is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES)
            ? -(var2x - var2x * 5.0)
            : -0.0;
        float var8 = var7.apply((double)var21).floatValue();
        float var22 = var21 + var8;
        com.google.common.base.Function<Double, Double> var9 = var2x -> var1.is(DamageTypeTags.DAMAGES_HELMET) && !this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            ? -(var2x - var2x * 0.75)
            : -0.0;
        float var10 = var9.apply((double)var22).floatValue();
        float var23 = var22 + var10;
        com.google.common.base.Function<Double, Double> var11 = var2x -> {
            if (UlyxConfig.isCombatDisableShieldEffectiveness()) {
                return 0.0;
            } else {
                return !this.canBlockAttack(var1, var2x.floatValue()) ? 0.0 : (double)(-this.resolveBlockedDamage(var1, var2x.floatValue()));
            }
        };
        float var12 = var11.apply((double)var23).floatValue();
        float var24 = var23 + var12;
        com.google.common.base.Function<Double, Double> var13 = var2x -> {
            if (var1.is(DamageTypeTags.BYPASSES_ARMOR)) {
                return -0.0;
            } else if (UlyxConfig.isCombatRevertArmorProtection()) {
                float var3x = Math.max(0.0F, Math.min(20.0F, (float)this.getArmorValue()));
                float var4 = var2x.floatValue() * (1.0F - var3x * 0.04F);
                return -(var2x - Math.max(var4, 0.0F));
            } else {
                return -(var2x - this.getDamageAfterArmorAbsorb(var1, var2x.floatValue()));
            }
        };
        float var14 = var13.apply((double)var24).floatValue();
        float var25 = var24 + var14;
        com.google.common.base.Function<Double, Double> var15 = var2x -> {
            if (!var1.is(DamageTypeTags.BYPASSES_EFFECTS) && this.hasEffect(MobEffects.RESISTANCE) && !var1.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
                int var3x = (this.getEffect(MobEffects.RESISTANCE).getAmplifier() + 1) * 5;
                int var4 = 25 - var3x;
                float var5x = var2x.floatValue() * var4;
                return -(var2x - Math.max(var5x / 25.0F, 0.0F));
            } else {
                return -0.0;
            }
        };
        float var16 = var15.apply((double)var25).floatValue();
        float var26 = var25 + var16;
        com.google.common.base.Function<Double, Double> var17 = var2x -> {
            float var3x = this.getDamageAfterMagicAbsorb(var1, var2x.floatValue());
            if (UlyxConfig.isCombatLegacyBlastProtection() && var1.is(DamageTypeTags.IS_EXPLOSION)) {
                float var4 = var2x.floatValue() * 0.2F;
                return -(var2x - Math.max(var3x, var4));
            } else {
                return -(var2x - var3x);
            }
        };
        float var18 = var17.apply((double)var26).floatValue();
        float var27 = var26 + var18;
        com.google.common.base.Function<Double, Double> var19 = var1x -> -Math.max(var1x - Math.max(var1x - this.getAbsorptionAmount(), 0.0), 0.0);
        float var20 = var19.apply((double)var27).floatValue();
        return CraftEventFactory.handleLivingEntityDamageEvent(
            this, var1, var2, var8, var10, var12, var14, var16, var18, var20, var7, var9, var11, var13, var15, var17, var19, (var2x, var3x) -> {
                var3x.put(DamageModifier.INVULNERABILITY_REDUCTION, var5);
                var2x.put(DamageModifier.INVULNERABILITY_REDUCTION, (double)var6);
            }
        );
    }

    protected boolean actuallyHurt(ServerLevel var1, DamageSource var2, float var3, EntityDamageEvent var4) {
        if (!this.isInvulnerableTo(var1, var2)) {
            if (var4.isCancelled()) {
                return false;
            } else {
                if (var2.getEntity() instanceof Player var5
                    && (!var5.isUsingItem() || !var5.getUseItem().has(DataComponents.KINETIC_WEAPON))
                    && !UlyxConfig.isCombatDisableHitDelay()) {
                    if (var5 instanceof ServerPlayer var22) {
                        if (new PlayerAttackEntityCooldownResetEvent(var22.getBukkitEntity(), this.getBukkitEntity(), var22.getAttackStrengthScale(0.0F))
                            .callEvent()) {
                            var22.resetOnlyAttackStrengthTicker();
                        }
                    } else {
                        var5.resetOnlyAttackStrengthTicker();
                    }
                }

                if (var4.getDamage(DamageModifier.RESISTANCE) < 0.0) {
                    float var11 = (float)(-var4.getDamage(DamageModifier.RESISTANCE));
                    if (var11 > 0.0F && var11 < 3.4028235E37F) {
                        if (this instanceof ServerPlayer) {
                            ((ServerPlayer)this).awardStat(Stats.DAMAGE_RESISTED, Math.round(var11 * 10.0F));
                        } else if (var2.getEntity() instanceof ServerPlayer) {
                            ((ServerPlayer)var2.getEntity()).awardStat(Stats.DAMAGE_DEALT_RESISTED, Math.round(var11 * 10.0F));
                        }
                    }
                }

                if (var2.is(DamageTypeTags.DAMAGES_HELMET) && !this.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
                    float var12 = (float)var4.getDamage();
                    var12 += (float)var4.getDamage(DamageModifier.INVULNERABILITY_REDUCTION);
                    var12 += (float)var4.getDamage(DamageModifier.BLOCKING);
                    var12 += (float)var4.getDamage(DamageModifier.FREEZING);
                    this.hurtHelmet(var2, var12);
                }

                if (!var2.is(DamageTypeTags.BYPASSES_ARMOR)) {
                    float var16 = (float)var4.getDamage();
                    var16 += (float)var4.getDamage(DamageModifier.INVULNERABILITY_REDUCTION);
                    var16 += (float)var4.getDamage(DamageModifier.BLOCKING);
                    var16 += (float)var4.getDamage(DamageModifier.FREEZING);
                    var16 += (float)var4.getDamage(DamageModifier.HARD_HAT);
                    this.hurtArmor(var2, var16);
                }

                if (var4.getDamage(DamageModifier.BLOCKING) < 0.0) {
                    this.blockingItemEffects(var1, var2, (float)(-var4.getDamage(DamageModifier.BLOCKING)));
                }

                boolean var21 = this instanceof Player;
                float var23 = (float)var4.getDamage();
                float var7 = (float)(-var4.getDamage(DamageModifier.ABSORPTION));
                this.setAbsorptionAmount(Math.max(this.getAbsorptionAmount() - var7, 0.0F));
                if (var7 > 0.0F && var7 < 3.4028235E37F && this instanceof Player var9) {
                    var9.awardStat(Stats.DAMAGE_ABSORBED, Math.round(var7 * 10.0F));
                }

                if (var7 > 0.0F && var7 < 3.4028235E37F && var2.getEntity() instanceof ServerPlayer var24) {
                    var24.awardStat(Stats.DAMAGE_DEALT_ABSORBED, Math.round(var7 * 10.0F));
                }

                if (!(var3 > 0.0F) && var21) {
                    if (var4.getDamage(DamageModifier.BLOCKING) < 0.0) {
                        if (this instanceof ServerPlayer) {
                            CriteriaTriggers.ENTITY_HURT_PLAYER.trigger((ServerPlayer)this, var2, var23, var3, true);
                            float var8 = (float)(-var4.getDamage(DamageModifier.BLOCKING));
                            if (var8 > 0.0F && var8 < 3.4028235E37F) {
                                ((ServerPlayer)this).awardStat(Stats.DAMAGE_BLOCKED_BY_SHIELD, Math.round(var23 * 10.0F));
                            }
                        }

                        if (var2.getEntity() instanceof ServerPlayer) {
                            CriteriaTriggers.PLAYER_HURT_ENTITY.trigger((ServerPlayer)var2.getEntity(), this, var2, var23, var3, true);
                        }

                        return !GlobalConfiguration.get().unsupportedSettings.skipVanillaDamageTickWhenShieldBlocked;
                    } else {
                        return true;
                    }
                } else {
                    if (var21) {
                        ((Player)this).causeFoodExhaustion(var2.getFoodExhaustion(), ExhaustionReason.DAMAGED);
                        if (var3 < 3.4028235E37F) {
                            ((Player)this).awardStat(Stats.DAMAGE_TAKEN, Math.round(var3 * 10.0F));
                        }
                    }

                    this.getCombatTracker().recordDamage(var2, var3);
                    this.setHealth(this.getHealth() - var3);
                    if (!var21) {
                        this.setAbsorptionAmount(this.getAbsorptionAmount() - var3);
                    }

                    this.gameEvent(GameEvent.ENTITY_DAMAGE);
                    return true;
                }
            }
        } else {
            return true;
        }
    }

    public CombatTracker getCombatTracker() {
        return this.combatTracker;
    }

    public @Nullable LivingEntity getKillCredit() {
        if (this.lastHurtByPlayer != null) {
            return (LivingEntity)this.lastHurtByPlayer.getEntity(this.level(), Player.class);
        } else {
            return this.lastHurtByMob != null ? (LivingEntity)this.lastHurtByMob.getEntity(this.level(), LivingEntity.class) : null;
        }
    }

    public final float getMaxHealth() {
        return (float)this.getAttributeValue(Attributes.MAX_HEALTH);
    }

    public final float getMaxAbsorption() {
        return (float)this.getAttributeValue(Attributes.MAX_ABSORPTION);
    }

    public final int getArrowCount() {
        return (Integer)super.entityData.get(DATA_ARROW_COUNT_ID);
    }

    public final void setArrowCount(int var1) {
        this.setArrowCount(var1, false);
    }

    public final void setArrowCount(int var1, boolean var2) {
        ArrowBodyCountChangeEvent var3 = CraftEventFactory.callArrowBodyCountChangeEvent(this, this.getArrowCount(), var1, var2);
        if (!var3.isCancelled()) {
            super.entityData.set(DATA_ARROW_COUNT_ID, var3.getNewAmount());
        }
    }

    public final int getStingerCount() {
        return (Integer)super.entityData.get(DATA_STINGER_COUNT_ID);
    }

    public final void setStingerCount(int var1) {
        super.entityData.set(DATA_STINGER_COUNT_ID, var1);
    }

    private int getCurrentSwingDuration() {
        ItemStack var1 = this.getItemInHand(InteractionHand.MAIN_HAND);
        int var2 = var1.getSwingAnimation().duration();
        if (MobEffectUtil.hasDigSpeed(this)) {
            return var2 - (1 + MobEffectUtil.getDigSpeedAmplification(this));
        } else {
            return this.hasEffect(MobEffects.MINING_FATIGUE) ? var2 + (1 + this.getEffect(MobEffects.MINING_FATIGUE).getAmplifier()) * 2 : var2;
        }
    }

    public void swing(InteractionHand var1) {
        this.swing(var1, false);
    }

    public void swing(InteractionHand var1, boolean var2) {
        if (!this.swinging || this.swingTime >= this.getCurrentSwingDuration() / 2 || this.swingTime < 0) {
            this.swingTime = -1;
            this.swinging = true;
            this.swingingArm = var1;
            if (this.level() instanceof ServerLevel) {
                ClientboundAnimatePacket var3 = new ClientboundAnimatePacket(this, var1 == InteractionHand.MAIN_HAND ? 0 : 3);
                ServerChunkCache var4 = ((ServerLevel)this.level()).getChunkSource();
                if (var2) {
                    var4.sendToTrackingPlayersAndSelf(this, var3);
                } else {
                    var4.sendToTrackingPlayers(this, var3);
                }
            }
        }
    }

    @Override
    public void handleDamageEvent(DamageSource var1) {
        this.walkAnimation.setSpeed(1.5F);
        super.invulnerableTime = this.invulnerableDuration;
        this.hurtDuration = 10;
        this.hurtTime = this.hurtDuration;
        SoundEvent var2 = this.getHurtSound(var1);
        if (var2 != null) {
            this.playSound(var2, this.getSoundVolume(), (super.random.nextFloat() - super.random.nextFloat()) * 0.2F + 1.0F);
        }

        this.lastDamageSource = var1;
        this.lastDamageStamp = this.level().getGameTime();
    }

    @Override
    public void handleEntityEvent(byte var1) {
        switch (var1) {
            case 2:
                this.onKineticHit();
                break;
            case 3:
                SoundEvent var2 = this.getDeathSound();
                if (var2 != null) {
                    this.playSound(var2, this.getSoundVolume(), (super.random.nextFloat() - super.random.nextFloat()) * 0.2F + 1.0F);
                }

                if (!(this instanceof Player)) {
                    this.setHealth(0.0F);
                    this.die(this.damageSources().generic());
                }
                break;
            case 46:
                short var3 = 128;

                for (int var4 = 0; var4 < 128; var4++) {
                    double var5 = var4 / 127.0;
                    float var7 = (super.random.nextFloat() - 0.5F) * 0.2F;
                    float var8 = (super.random.nextFloat() - 0.5F) * 0.2F;
                    float var9 = (super.random.nextFloat() - 0.5F) * 0.2F;
                    double var10 = Mth.lerp(var5, super.xo, this.getX()) + (super.random.nextDouble() - 0.5) * this.getBbWidth() * 2.0;
                    double var12 = Mth.lerp(var5, super.yo, this.getY()) + super.random.nextDouble() * this.getBbHeight();
                    double var14 = Mth.lerp(var5, super.zo, this.getZ()) + (super.random.nextDouble() - 0.5) * this.getBbWidth() * 2.0;
                    this.level().addParticle(ParticleTypes.PORTAL, var10, var12, var14, var7, var8, var9);
                }
                break;
            case 47:
                this.breakItem(this.getItemBySlot(EquipmentSlot.MAINHAND));
                break;
            case 48:
                this.breakItem(this.getItemBySlot(EquipmentSlot.OFFHAND));
                break;
            case 49:
                this.breakItem(this.getItemBySlot(EquipmentSlot.HEAD));
                break;
            case 50:
                this.breakItem(this.getItemBySlot(EquipmentSlot.CHEST));
                break;
            case 51:
                this.breakItem(this.getItemBySlot(EquipmentSlot.LEGS));
                break;
            case 52:
                this.breakItem(this.getItemBySlot(EquipmentSlot.FEET));
                break;
            case 54:
                HoneyBlock.showJumpParticles(this);
                break;
            case 55:
                this.swapHandItems();
                break;
            case 60:
                this.makePoofParticles();
                break;
            case 65:
                this.breakItem(this.getItemBySlot(EquipmentSlot.BODY));
                break;
            case 67:
                this.makeDrownParticles();
                break;
            case 68:
                this.breakItem(this.getItemBySlot(EquipmentSlot.SADDLE));
                break;
            default:
                super.handleEntityEvent(var1);
        }
    }

    public float getTicksSinceLastKineticHitFeedback(float var1) {
        return this.lastKineticHitFeedbackTime < 0L ? 0.0F : (float)(this.level().getGameTime() - this.lastKineticHitFeedbackTime) + var1;
    }

    public void makePoofParticles() {
        for (int var1 = 0; var1 < 20; var1++) {
            double var2 = super.random.nextGaussian() * 0.02;
            double var4 = super.random.nextGaussian() * 0.02;
            double var6 = super.random.nextGaussian() * 0.02;
            double var8 = 10.0;
            this.level()
                .addParticle(
                    ParticleTypes.POOF,
                    this.getRandomX(1.0) - var2 * 10.0,
                    this.getRandomY() - var4 * 10.0,
                    this.getRandomZ(1.0) - var6 * 10.0,
                    var2,
                    var4,
                    var6
                );
        }
    }

    private void makeDrownParticles() {
        Vec3 var1 = this.getDeltaMovement();

        for (int var2 = 0; var2 < 8; var2++) {
            double var3 = super.random.triangle(0.0, 1.0);
            double var5 = super.random.triangle(0.0, 1.0);
            double var7 = super.random.triangle(0.0, 1.0);
            this.level().addParticle(ParticleTypes.BUBBLE, this.getX() + var3, this.getY() + var5, this.getZ() + var7, var1.x, var1.y, var1.z);
        }
    }

    private void onKineticHit() {
        if (this.level().getGameTime() - this.lastKineticHitFeedbackTime > 10L) {
            this.lastKineticHitFeedbackTime = this.level().getGameTime();
            KineticWeapon var1 = (KineticWeapon)this.useItem.get(DataComponents.KINETIC_WEAPON);
            if (var1 != null) {
                var1.makeLocalHitSound(this);
            }
        }
    }

    private void swapHandItems() {
        ItemStack var1 = this.getItemBySlot(EquipmentSlot.OFFHAND);
        this.setItemSlot(EquipmentSlot.OFFHAND, this.getItemBySlot(EquipmentSlot.MAINHAND));
        this.setItemSlot(EquipmentSlot.MAINHAND, var1);
    }

    @Override
    protected void onBelowWorld() {
        this.hurt(this.damageSources().fellOutOfWorld(), this.level().getWorld().getVoidDamageAmount());
    }

    protected void updateSwingTime() {
        int var1 = this.getCurrentSwingDuration();
        if (this.swinging) {
            this.swingTime++;
            if (this.swingTime >= var1) {
                this.swingTime = 0;
                this.swinging = false;
            }
        } else {
            this.swingTime = 0;
        }

        this.attackAnim = (float)this.swingTime / var1;
    }

    public @Nullable AttributeInstance getAttribute(Holder<Attribute> var1) {
        return this.getAttributes().getInstance(var1);
    }

    public double getAttributeValue(Holder<Attribute> var1) {
        return this.getAttributes().getValue(var1);
    }

    public double getAttributeBaseValue(Holder<Attribute> var1) {
        return this.getAttributes().getBaseValue(var1);
    }

    public AttributeMap getAttributes() {
        return this.attributes;
    }

    public ItemStack getMainHandItem() {
        return this.getItemBySlot(EquipmentSlot.MAINHAND);
    }

    public ItemStack getOffhandItem() {
        return this.getItemBySlot(EquipmentSlot.OFFHAND);
    }

    public ItemStack getItemHeldByArm(HumanoidArm var1) {
        return this.getMainArm() == var1 ? this.getMainHandItem() : this.getOffhandItem();
    }

    @Override
    public ItemStack getWeaponItem() {
        return this.getMainHandItem();
    }

    public AttackRange entityAttackRange() {
        AttackRange var1 = (AttackRange)this.getActiveItem().get(DataComponents.ATTACK_RANGE);
        return var1 != null ? var1 : AttackRange.defaultFor(this);
    }

    public ItemStack getActiveItem() {
        return this.isUsingItem() ? this.getUseItem() : this.getMainHandItem();
    }

    public boolean isHolding(net.minecraft.world.item.Item var1) {
        return this.isHolding((Predicate<ItemStack>)(var1x -> var1x.is(var1)));
    }

    public boolean isHolding(Predicate<ItemStack> var1) {
        return var1.test(this.getMainHandItem()) || var1.test(this.getOffhandItem());
    }

    public ItemStack getItemInHand(InteractionHand var1) {
        if (var1 == InteractionHand.MAIN_HAND) {
            return this.getItemBySlot(EquipmentSlot.MAINHAND);
        } else if (var1 == InteractionHand.OFF_HAND) {
            return this.getItemBySlot(EquipmentSlot.OFFHAND);
        } else {
            throw new IllegalArgumentException("Invalid hand " + var1);
        }
    }

    public void setItemInHand(InteractionHand var1, ItemStack var2) {
        if (var1 == InteractionHand.MAIN_HAND) {
            this.setItemSlot(EquipmentSlot.MAINHAND, var2);
        } else {
            if (var1 != InteractionHand.OFF_HAND) {
                throw new IllegalArgumentException("Invalid hand " + var1);
            }

            this.setItemSlot(EquipmentSlot.OFFHAND, var2);
        }
    }

    public boolean hasItemInSlot(EquipmentSlot var1) {
        return !this.getItemBySlot(var1).isEmpty();
    }

    public boolean canUseSlot(EquipmentSlot var1) {
        return true;
    }

    public ItemStack getItemBySlot(EquipmentSlot var1) {
        return this.equipment.get(var1);
    }

    public void setItemSlot(EquipmentSlot var1, ItemStack var2) {
        this.setItemSlot(var1, var2, false);
    }

    public void setItemSlot(EquipmentSlot var1, ItemStack var2, boolean var3) {
        this.onEquipItem(var1, this.equipment.set(var1, var2), var2, var3);
    }

    public float getArmorCoverPercentage() {
        int var1 = 0;
        int var2 = 0;

        for (EquipmentSlot var4 : EquipmentSlotGroup.ARMOR) {
            if (var4.getType() == Type.HUMANOID_ARMOR) {
                ItemStack var5 = this.getItemBySlot(var4);
                if (!var5.isEmpty()) {
                    var2++;
                }

                var1++;
            }
        }

        return var1 > 0 ? (float)var2 / var1 : 0.0F;
    }

    @Override
    public void setSprinting(boolean var1) {
        super.setSprinting(var1);
        AttributeInstance var2 = this.getAttribute(Attributes.MOVEMENT_SPEED);
        var2.removeModifier(SPEED_MODIFIER_SPRINTING.id());
        if (var1) {
            var2.addTransientModifier(SPEED_MODIFIER_SPRINTING);
        }
    }

    public float getSoundVolume() {
        return 1.0F;
    }

    public float getVoicePitch() {
        return this.isBaby()
            ? (super.random.nextFloat() - super.random.nextFloat()) * 0.2F + 1.5F
            : (super.random.nextFloat() - super.random.nextFloat()) * 0.2F + 1.0F;
    }

    protected boolean isImmobile() {
        return this.isDeadOrDying();
    }

    @Override
    public void push(Entity var1) {
        if (!this.isSleeping()) {
            super.push(var1);
        }
    }

    private void dismountVehicle(Entity var1) {
        Vec3 var2;
        if (this.isRemoved()) {
            var2 = this.position();
        } else if (!var1.isRemoved() && !this.level().getBlockState(var1.blockPosition()).is(BlockTags.PORTALS)) {
            var2 = var1.getDismountLocationForPassenger(this);
        } else {
            double var3 = Math.max(this.getY(), var1.getY());
            var2 = new Vec3(this.getX(), var3, this.getZ());
            boolean var5 = this.getBbWidth() <= 4.0F && this.getBbHeight() <= 4.0F;
            if (var5) {
                double var6 = this.getBbHeight() / 2.0;
                Vec3 var8 = var2.add(0.0, var6, 0.0);
                VoxelShape var9 = Shapes.create(AABB.ofSize(var8, this.getBbWidth(), this.getBbHeight(), this.getBbWidth()));
                var2 = this.level()
                    .findFreePosition(this, var9, var8, this.getBbWidth(), this.getBbHeight(), this.getBbWidth())
                    .map(var2x -> var2x.add(0.0, -var6, 0.0))
                    .orElse(var2);
            }
        }

        this.dismountTo(var2.x, var2.y, var2.z);
    }

    @Override
    public boolean shouldShowName() {
        return this.isCustomNameVisible();
    }

    protected float getJumpPower() {
        return this.getJumpPower(1.0F);
    }

    protected float getJumpPower(float var1) {
        return (float)this.getAttributeValue(Attributes.JUMP_STRENGTH) * var1 * this.getBlockJumpFactor() + this.getJumpBoostPower();
    }

    public float getJumpBoostPower() {
        return this.hasEffect(MobEffects.JUMP_BOOST) ? 0.1F * (this.getEffect(MobEffects.JUMP_BOOST).getAmplifier() + 1.0F) : 0.0F;
    }

    @VisibleForTesting
    public void jumpFromGround() {
        float var1 = this.getJumpPower();
        if (!(var1 <= 1.0E-5F)) {
            Vec3 var2 = this.getDeltaMovement();
            long var3 = System.nanoTime();
            boolean var5 = true;
            if (this instanceof Player) {
                var5 = false;
                if (var3 - this.lastJumpTime > 250000000L) {
                    this.lastJumpTime = var3;
                    var5 = true;
                }
            }

            this.setDeltaMovement(var2.x, Math.max((double)var1, var2.y), var2.z);
            if (this.isSprinting()) {
                float var6 = this.getYRot() * (float) (Math.PI / 180.0);
                if (var5) {
                    this.addDeltaMovement(new Vec3(-Mth.sin(var6) * 0.2, 0.0, Mth.cos(var6) * 0.2));
                }
            }

            super.needsSync = true;
        }
    }

    protected void goDownInWater() {
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.04F, 0.0));
    }

    protected void jumpInLiquid(TagKey<net.minecraft.world.level.material.Fluid> var1) {
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.04F, 0.0));
    }

    protected float getWaterSlowDown() {
        return 0.8F;
    }

    public boolean canStandOnFluid(FluidState var1) {
        return false;
    }

    @Override
    protected double getDefaultGravity() {
        return this.getAttributeValue(Attributes.GRAVITY);
    }

    protected double getEffectiveGravity() {
        boolean var1 = this.getDeltaMovement().y <= 0.0;
        return var1 && this.hasEffect(MobEffects.SLOW_FALLING) ? Math.min(this.getGravity(), 0.01) : this.getGravity();
    }

    public void travel(Vec3 var1) {
        if (this.shouldTravelInFluid(this.level().getFluidState(this.blockPosition()))) {
            this.travelInFluid(var1);
        } else if (this.isFallFlying()) {
            this.travelFallFlying(var1);
        } else {
            this.travelInAir(var1);
        }
    }

    protected boolean shouldTravelInFluid(FluidState var1) {
        return (this.isInWater() || this.isInLava()) && this.isAffectedByFluids() && !this.canStandOnFluid(var1);
    }

    protected void travelFlying(Vec3 var1, float var2) {
        this.travelFlying(var1, 0.02F, 0.02F, var2);
    }

    protected void travelFlying(Vec3 var1, float var2, float var3, float var4) {
        if (this.isInWater()) {
            this.moveRelative(var2, var1);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.8F));
        } else if (this.isInLava()) {
            this.moveRelative(var3, var1);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.5));
        } else {
            this.moveRelative(var4, var1);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.91F));
        }
    }

    private void travelInAir(Vec3 var1) {
        BlockPos var2 = this.getBlockPosBelowThatAffectsMyMovement();
        float var3 = this.onGround() ? this.level().getBlockState(var2).getBlock().getFriction() : 1.0F;
        float var4 = var3 * 0.91F;
        Vec3 var5 = this.handleRelativeFrictionAndCalculateMovement(var1, var3);
        double var6 = var5.y;
        MobEffectInstance var8 = this.getEffect(MobEffects.LEVITATION);
        if (var8 != null) {
            var6 += (0.05 * (var8.getAmplifier() + 1) - var5.y) * 0.2;
        } else if (!this.level().isClientSide() || this.level().hasChunkAt(var2)) {
            var6 -= this.getEffectiveGravity();
        } else if (this.getY() > this.level().getMinY()) {
            var6 = -0.1;
        } else {
            var6 = 0.0;
        }

        if (this.shouldDiscardFriction()) {
            this.setDeltaMovement(var5.x, var6, var5.z);
        } else {
            float var9 = this instanceof FlyingAnimal ? var4 : 0.98F;
            this.setDeltaMovement(var5.x * var4, var6 * var9, var5.z * var4);
        }
    }

    private void travelInFluid(Vec3 var1) {
        boolean var2 = this.getDeltaMovement().y <= 0.0;
        double var3 = this.getY();
        double var5 = this.getEffectiveGravity();
        if (this.isInWater()) {
            this.travelInWater(var1, var5, var2, var3);
            this.floatInWaterWhileRidden();
        } else {
            this.travelInLava(var1, var5, var2, var3);
        }
    }

    protected void travelInWater(Vec3 var1, double var2, boolean var4, double var5) {
        float var7 = this.isSprinting() ? 0.9F : this.getWaterSlowDown();
        float var8 = 0.02F;
        float var9 = (float)this.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY);
        if (!this.onGround()) {
            var9 *= 0.5F;
        }

        if (var9 > 0.0F) {
            var7 += (0.54600006F - var7) * var9;
            var8 += (this.getSpeed() - var8) * var9;
        }

        if (this.hasEffect(MobEffects.DOLPHINS_GRACE)) {
            var7 = 0.96F;
        }

        this.moveRelative(var8, var1);
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 var10 = this.getDeltaMovement();
        if (super.horizontalCollision && this.onClimbable()) {
            var10 = new Vec3(var10.x, 0.2, var10.z);
        }

        var10 = var10.multiply(var7, 0.8F, var7);
        this.setDeltaMovement(this.getFluidFallingAdjustedMovement(var2, var4, var10));
        this.jumpOutOfFluid(var5);
    }

    private void travelInLava(Vec3 var1, double var2, boolean var4, double var5) {
        this.moveRelative(0.02F, var1);
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (this.getFluidHeight(FluidTags.LAVA) <= this.getFluidJumpThreshold()) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, 0.8F, 0.5));
            Vec3 var7 = this.getFluidFallingAdjustedMovement(var2, var4, this.getDeltaMovement());
            this.setDeltaMovement(var7);
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.5));
        }

        if (var2 != 0.0) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -var2 / 4.0, 0.0));
        }

        this.jumpOutOfFluid(var5);
    }

    private void jumpOutOfFluid(double var1) {
        Vec3 var3 = this.getDeltaMovement();
        if (super.horizontalCollision && this.isFree(var3.x, var3.y + 0.6F - this.getY() + var1, var3.z)) {
            this.setDeltaMovement(var3.x, 0.3F, var3.z);
        }
    }

    private void floatInWaterWhileRidden() {
        boolean var1 = this.getType().is(EntityTypeTags.CAN_FLOAT_WHILE_RIDDEN);
        if (var1 && this.isVehicle() && this.getFluidHeight(FluidTags.WATER) > this.getFluidJumpThreshold()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.04F, 0.0));
        }
    }

    private void travelFallFlying(Vec3 var1) {
        if (this.onClimbable()) {
            this.travelInAir(var1);
            this.stopFallFlying();
        } else {
            Vec3 var2 = this.getDeltaMovement();
            double var3 = var2.horizontalDistance();
            this.setDeltaMovement(this.updateFallFlyingMovement(var2));
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (!this.level().isClientSide()) {
                double var5 = this.getDeltaMovement().horizontalDistance();
                this.handleFallFlyingCollisions(var3, var5);
            }
        }
    }

    public void stopFallFlying() {
        if (!CraftEventFactory.callToggleGlideEvent(this, false).isCancelled()) {
            this.setSharedFlag(7, true);
            this.setSharedFlag(7, false);
        }
    }

    private Vec3 updateFallFlyingMovement(Vec3 var1) {
        Vec3 var2 = this.getLookAngle();
        float var3 = this.getXRot() * (float) (Math.PI / 180.0);
        double var4 = Math.sqrt(var2.x * var2.x + var2.z * var2.z);
        double var6 = var1.horizontalDistance();
        double var8 = this.getEffectiveGravity();
        double var10 = Mth.square(Math.cos(var3));
        var1 = var1.add(0.0, var8 * (-1.0 + var10 * 0.75), 0.0);
        if (var1.y < 0.0 && var4 > 0.0) {
            double var12 = var1.y * -0.1 * var10;
            var1 = var1.add(var2.x * var12 / var4, var12, var2.z * var12 / var4);
        }

        if (var3 < 0.0F && var4 > 0.0) {
            double var15 = var6 * -Mth.sin(var3) * 0.04;
            var1 = var1.add(-var2.x * var15 / var4, var15 * 3.2, -var2.z * var15 / var4);
        }

        if (var4 > 0.0) {
            var1 = var1.add((var2.x / var4 * var6 - var1.x) * 0.1, 0.0, (var2.z / var4 * var6 - var1.z) * 0.1);
        }

        return var1.multiply(0.99F, 0.98F, 0.99F);
    }

    private void handleFallFlyingCollisions(double var1, double var3) {
        if (super.horizontalCollision) {
            double var5 = var1 - var3;
            float var7 = (float)(var5 * 10.0 - 3.0);
            if (var7 > 0.0F) {
                this.playSound(this.getFallDamageSound((int)var7), 1.0F, 1.0F);
                this.hurt(this.damageSources().flyIntoWall(), var7);
            }
        }
    }

    private void travelRidden(Player var1, Vec3 var2) {
        Vec3 var3 = this.getRiddenInput(var1, var2);
        this.tickRidden(var1, var3);
        if (this.canSimulateMovement()) {
            this.setSpeed(this.getRiddenSpeed(var1));
            this.travel(var3);
        } else {
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    protected void tickRidden(Player var1, Vec3 var2) {
    }

    protected Vec3 getRiddenInput(Player var1, Vec3 var2) {
        return var2;
    }

    protected float getRiddenSpeed(Player var1) {
        return this.getSpeed();
    }

    public void calculateEntityAnimation(boolean var1) {
        float var2 = (float)Mth.length(this.getX() - super.xo, var1 ? this.getY() - super.yo : 0.0, this.getZ() - super.zo);
        if (!this.isPassenger() && this.isAlive()) {
            this.updateWalkAnimation(var2);
        } else {
            this.walkAnimation.stop();
        }
    }

    protected void updateWalkAnimation(float var1) {
        float var2 = Math.min(var1 * 4.0F, 1.0F);
        this.walkAnimation.update(var2, 0.4F, this.isBaby() ? 3.0F : 1.0F);
    }

    private Vec3 handleRelativeFrictionAndCalculateMovement(Vec3 var1, float var2) {
        this.moveRelative(this.getFrictionInfluencedSpeed(var2), var1);
        this.setDeltaMovement(this.handleOnClimbable(this.getDeltaMovement()));
        this.move(MoverType.SELF, this.getDeltaMovement());
        Vec3 var3 = this.getDeltaMovement();
        if ((super.horizontalCollision || this.jumping) && (this.onClimbable() || super.wasInPowderSnow && PowderSnowBlock.canEntityWalkOnPowderSnow(this))) {
            var3 = new Vec3(var3.x, 0.2, var3.z);
        }

        return var3;
    }

    public Vec3 getFluidFallingAdjustedMovement(double var1, boolean var3, Vec3 var4) {
        if (var1 != 0.0 && !this.isSprinting()) {
            double var5;
            if (var3 && Math.abs(var4.y - 0.005) >= 0.003 && Math.abs(var4.y - var1 / 16.0) < 0.003) {
                var5 = -0.003;
            } else {
                var5 = var4.y - var1 / 16.0;
            }

            return new Vec3(var4.x, var5, var4.z);
        } else {
            return var4;
        }
    }

    private Vec3 handleOnClimbable(Vec3 var1) {
        if (this.onClimbable()) {
            this.resetFallDistance();
            float var2 = 0.15F;
            double var3 = Mth.clamp(var1.x, -0.15F, 0.15F);
            double var5 = Mth.clamp(var1.z, -0.15F, 0.15F);
            double var7 = Math.max(var1.y, -0.15F);
            if (var7 < 0.0 && !this.getInBlockState().is(Blocks.SCAFFOLDING) && this.isSuppressingSlidingDownLadder() && this instanceof Player) {
                var7 = 0.0;
            }

            var1 = new Vec3(var3, var7, var5);
        }

        return var1;
    }

    private float getFrictionInfluencedSpeed(float var1) {
        return this.onGround() ? this.getSpeed() * (0.21600002F / (var1 * var1 * var1)) : this.getFlyingSpeed();
    }

    protected float getFlyingSpeed() {
        return this.getControllingPassenger() instanceof Player ? this.getSpeed() * 0.1F : 0.02F;
    }

    public float getSpeed() {
        return this.speed;
    }

    public void setSpeed(float var1) {
        this.speed = var1;
    }

    public boolean doHurtTarget(ServerLevel var1, Entity var2) {
        this.setLastHurtMob(var2);
        return false;
    }

    public void causeExtraKnockback(Entity var1, float var2, Vec3 var3) {
        if (var2 > 0.0F && var1 instanceof LivingEntity var4) {
            var4.knockback(
                var2,
                Mth.sin(this.getYRot() * (float) (Math.PI / 180.0)),
                -Mth.cos(this.getYRot() * (float) (Math.PI / 180.0)),
                this,
                io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.ENTITY_ATTACK
            );
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
        }
    }

    protected void playAttackSound() {
    }

    @Override
    public void inactiveTick() {
        super.inactiveTick();
        this.noActionTime++;
    }

    @Override
    public void tick() {
        super.tick();
        this.updatingUsingItem();
        this.updateSwimAmount();
        if (!this.level().isClientSide()) {
            int var1 = this.getArrowCount();
            if (var1 > 0) {
                if (this.removeArrowTime <= 0) {
                    this.removeArrowTime = 20 * (30 - var1);
                }

                this.removeArrowTime--;
                if (this.removeArrowTime <= 0) {
                    this.setArrowCount(var1 - 1);
                }
            }

            int var2 = this.getStingerCount();
            if (var2 > 0) {
                if (this.removeStingerTime <= 0) {
                    this.removeStingerTime = 20 * (30 - var2);
                }

                this.removeStingerTime--;
                if (this.removeStingerTime <= 0) {
                    this.setStingerCount(var2 - 1);
                }
            }

            if (this.equipmentUpdatePending || this.isMobTickDue(UlyxConfig.getPerformanceTickingEntityTicksBetweenEquipmentUpdate())) {
                this.detectEquipmentUpdates();
            }
            if (super.tickCount % 20 == 0) {
                this.getCombatTracker().recheckStatus();
            }

            if (this.isSleeping() && (!this.canInteractWithLevel() || !this.checkBedExists())) {
                this.stopSleeping();
            }
        }

        if (!this.isRemoved()) {
            this.aiStep();
        }

        double var9 = this.getX() - super.xo;
        double var3 = this.getZ() - super.zo;
        float var5 = (float)(var9 * var9 + var3 * var3);
        float var6 = this.yBodyRot;
        if (var5 > 0.0025000002F) {
            float var7 = (float)Mth.atan2(var3, var9) * (180.0F / (float)Math.PI) - 90.0F;
            float var8 = Mth.abs(Mth.wrapDegrees(this.getYRot()) - var7);
            if (95.0F < var8 && var8 < 265.0F) {
                var6 = var7 - 180.0F;
            } else {
                var6 = var7;
            }
        }

        if (this.attackAnim > 0.0F) {
            var6 = this.getYRot();
        }

        ProfilerFiller var10 = Profiler.get();
        var10.push("headTurn");
        this.tickHeadTurn(var6);
        var10.pop();
        var10.push("rangeChecks");
        super.yRotO = super.yRotO + Math.round((this.getYRot() - super.yRotO) / 360.0F) * 360.0F;
        this.yBodyRotO = this.yBodyRotO + Math.round((this.yBodyRot - this.yBodyRotO) / 360.0F) * 360.0F;
        super.xRotO = super.xRotO + Math.round((this.getXRot() - super.xRotO) / 360.0F) * 360.0F;
        this.yHeadRotO = this.yHeadRotO + Math.round((this.yHeadRot - this.yHeadRotO) / 360.0F) * 360.0F;
        var10.pop();
        if (this.isFallFlying()) {
            this.fallFlyTicks++;
        } else {
            this.fallFlyTicks = 0;
        }

        if (this.isSleeping()) {
            this.setXRot(0.0F);
        }

        this.refreshDirtyAttributes();
        this.elytraAnimationState.tick();
    }

    public boolean wasRecentlyStabbed(Entity var1, int var2) {
        return this.recentKineticEnemies != null
            && this.recentKineticEnemies.containsKey(var1)
            && this.level().getGameTime() - this.recentKineticEnemies.getLong(var1) < var2;
    }

    public void rememberStabbedEntity(Entity var1) {
        if (this.recentKineticEnemies != null) {
            this.recentKineticEnemies.put(var1, this.level().getGameTime());
        }
    }

    public int stabbedEntities(Predicate<Entity> var1) {
        return this.recentKineticEnemies == null ? 0 : (int)this.recentKineticEnemies.keySet().stream().filter(var1).count();
    }

    public boolean stabAttack(EquipmentSlot var1, Entity var2, float var3, boolean var4, boolean var5, boolean var6) {
        if (!(this.level() instanceof ServerLevel var7)) {
            return false;
        } else {
            ItemStack var15 = this.getItemBySlot(var1);
            DamageSource var9 = var15.getDamageSource(this, () -> this.damageSources().mobAttack(this));
            float var10 = EnchantmentHelper.modifyDamage(var7, var15, var2, var9, var3);
            Vec3 var11 = var2.getDeltaMovement();
            boolean var12 = var4 && var2.hurtServer(var7, var9, var10);
            boolean var13 = var5 | var12;
            if (var5) {
                this.causeExtraKnockback(var2, 0.4F + this.getKnockback(var2, var9), var11);
            }

            if (var6 && var2.isPassenger()) {
                var13 = true;
                var2.stopRiding();
            }

            if (var2 instanceof LivingEntity var14) {
                var15.hurtEnemy(var14, this);
            }

            if (var12) {
                EnchantmentHelper.doPostAttackEffects(var7, var2, var9);
            }

            if (!var13) {
                return false;
            } else {
                this.setLastHurtMob(var2);
                this.playAttackSound();
                return true;
            }
        }
    }

    public void onAttack() {
    }

    private boolean isMobTickDue(int interval) {
        return interval <= 1 || !(this instanceof Mob) || ((long)super.tickCount + this.getId()) % interval == 0;
    }

    public void detectEquipmentUpdates() {
        // Clear before callbacks so equipment changes made by listeners stay pending.
        this.equipmentUpdatePending = false;
        Map var1 = this.collectEquipmentChanges();
        if (var1 != null) {
            this.handleHandSwap(var1);
            if (!var1.isEmpty()) {
                this.handleEquipmentChanges(var1);
            }
        }
    }

    private @Nullable Map<EquipmentSlot, ItemStack> collectEquipmentChanges() {
        EnumMap<EquipmentSlot, ItemStack> var1 = null;
        EnumMap<org.bukkit.inventory.EquipmentSlot, EquipmentChange> var2 = null;

        record EquipmentChangeImpl(org.bukkit.inventory.ItemStack oldItem, org.bukkit.inventory.ItemStack newItem) implements EquipmentChange {
            public org.bukkit.inventory.ItemStack oldItem() {
                return this.oldItem.clone();
            }

            public org.bukkit.inventory.ItemStack newItem() {
                return this.newItem.clone();
            }
        }

        for (EquipmentSlot var4 : EquipmentSlot.VALUES) {
            ItemStack var5 = this.lastEquipmentItems.get(var4);
            ItemStack var6 = this.getItemBySlot(var4);
            if (this.equipmentHasChanged(var5, var6)) {
                org.bukkit.inventory.ItemStack var7 = CraftItemStack.asBukkitCopy(var5);
                org.bukkit.inventory.ItemStack var8 = CraftItemStack.asBukkitCopy(var6);
                if (this instanceof ServerPlayer && var4.getType() == Type.HUMANOID_ARMOR) {
                    new PlayerArmorChangeEvent((org.bukkit.entity.Player)this.getBukkitEntity(), SlotType.valueOf(var4.name()), var7, var8).callEvent();
                }

                if (var1 == null) {
                    var1 = Maps.newEnumMap(EquipmentSlot.class);
                    var2 = Maps.newEnumMap(org.bukkit.inventory.EquipmentSlot.class);
                }

                var1.put(var4, var6);
                var2.put(CraftEquipmentSlot.getSlot(var4), new EquipmentChangeImpl(var7, var8));
                AttributeMap var9 = this.getAttributes();
                if (!var5.isEmpty()) {
                    this.stopLocationBasedEffects(var5, var4, var9);
                }
            }
        }

        if (var1 != null) {
            for (Entry<EquipmentSlot, ItemStack> var11 : var1.entrySet()) {
                EquipmentSlot var12 = var11.getKey();
                ItemStack var13 = var11.getValue();
                if (!var13.isEmpty() && !var13.isBroken()) {
                    var13.forEachModifier(var12, (var1x, var2x) -> {
                        AttributeInstance var3 = this.attributes.getInstance(var1x);
                        if (var3 != null) {
                            var3.removeModifier(var2x.id());
                            var3.addTransientModifier(var2x);
                        }
                    });
                    if (this.level() instanceof ServerLevel var14) {
                        EnchantmentHelper.runLocationChangedEffects(var14, var13, this, var12);
                    }
                }
            }

            new EntityEquipmentChangedEvent(this.getBukkitLivingEntity(), var2).callEvent();
        }

        return var1;
    }

    public boolean equipmentHasChanged(ItemStack var1, ItemStack var2) {
        return !ItemStack.matches(var2, var1);
    }

    private void handleHandSwap(Map<EquipmentSlot, ItemStack> var1) {
        ItemStack var2 = (ItemStack)var1.get(EquipmentSlot.MAINHAND);
        ItemStack var3 = (ItemStack)var1.get(EquipmentSlot.OFFHAND);
        if (var2 != null
            && var3 != null
            && ItemStack.matches(var2, this.lastEquipmentItems.get(EquipmentSlot.OFFHAND))
            && ItemStack.matches(var3, this.lastEquipmentItems.get(EquipmentSlot.MAINHAND))) {
            ((ServerLevel)this.level()).getChunkSource().sendToTrackingPlayers(this, new ClientboundEntityEventPacket(this, (byte)55));
            var1.remove(EquipmentSlot.MAINHAND);
            var1.remove(EquipmentSlot.OFFHAND);
            this.lastEquipmentItems.put(EquipmentSlot.MAINHAND, var2.copy());
            this.lastEquipmentItems.put(EquipmentSlot.OFFHAND, var3.copy());
        }
    }

    private void handleEquipmentChanges(Map<EquipmentSlot, ItemStack> var1) {
        ArrayList var2 = Lists.newArrayListWithCapacity(var1.size());
        var1.forEach((var2x, var3) -> {
            ItemStack var4 = var3.copy();
            var2.add(Pair.of(var2x, var4));
            this.lastEquipmentItems.put(var2x, var4);
        });
        ((ServerLevel)this.level()).getChunkSource().sendToTrackingPlayers(this, new ClientboundSetEquipmentPacket(this.getId(), var2, true));
    }

    protected void tickHeadTurn(float var1) {
        float var2 = Mth.wrapDegrees(var1 - this.yBodyRot);
        this.yBodyRot += var2 * 0.3F;
        float var3 = Mth.wrapDegrees(this.getYRot() - this.yBodyRot);
        float var4 = this.getMaxHeadRotationRelativeToBody();
        if (Math.abs(var3) > var4) {
            this.yBodyRot = this.yBodyRot + (var3 - Mth.sign(var3) * var4);
        }
    }

    protected float getMaxHeadRotationRelativeToBody() {
        return 50.0F;
    }

    protected void applyInput() {
        this.xxa *= 0.98F;
        this.zza *= 0.98F;
    }

    public boolean isSensitiveToWater() {
        return false;
    }

    public boolean isJumping() {
        return this.jumping;
    }

    protected void updateFallFlying() {
        this.checkFallDistanceAccumulation();
        if (!this.level().isClientSide()) {
            if (!this.canGlide()) {
                if (this.getSharedFlag(7) && !CraftEventFactory.callToggleGlideEvent(this, false).isCancelled()) {
                    this.setSharedFlag(7, false);
                }

                return;
            }

            int var1 = this.fallFlyTicks + 1;
            if (var1 % 10 == 0) {
                int var2 = var1 / 10;
                if (var2 % 2 == 0) {
                    List var3 = EquipmentSlot.VALUES.stream().filter(var1x -> canGlideUsing(this.getItemBySlot(var1x), var1x)).toList();
                    EquipmentSlot var4 = (EquipmentSlot)Util.getRandom(var3, super.random);
                    this.getItemBySlot(var4).hurtAndBreak(1, this, var4);
                }

                this.gameEvent(GameEvent.ELYTRA_GLIDE);
            }
        }
    }

    protected boolean canGlide() {
        if (!this.onGround() && !this.isPassenger() && !this.hasEffect(MobEffects.LEVITATION)) {
            for (EquipmentSlot var2 : EquipmentSlot.VALUES) {
                if (canGlideUsing(this.getItemBySlot(var2), var2)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    protected void serverAiStep() {
    }

    protected void checkAutoSpinAttack(AABB var1, AABB var2) {
        AABB var3 = var1.minmax(var2);
        List<Entity> var4 = this.level().getEntities(this, var3);
        int var5 = 0;
        if (!var4.isEmpty()) {
            for (Entity var7 : var4) {
                if (this instanceof ServerPlayer var8 && !var8.getBukkitEntity().canSee(var7.getBukkitEntity())) {
                    var5++;
                } else if (var7 instanceof LivingEntity) {
                    if (new EntityAttemptSpinAttackEvent(this.getBukkitLivingEntity(), ((LivingEntity)var7).getBukkitLivingEntity()).callEvent()) {
                        this.doAutoAttackOnTouch((LivingEntity)var7);
                        this.autoSpinAttackTicks = 0;
                        this.setDeltaMovement(this.getDeltaMovement().scale(-0.2));
                        break;
                    }

                    var5++;
                }
            }
        }

        if (super.horizontalCollision && var5 == var4.size()) {
            this.autoSpinAttackTicks = 0;
        }

        if (!this.level().isClientSide() && this.autoSpinAttackTicks <= 0) {
            this.setLivingEntityFlag(4, false);
            this.autoSpinAttackDmg = 0.0F;
            this.autoSpinAttackItemStack = null;
        }
    }

    protected void doPush(Entity var1) {
        var1.push(this);
    }

    protected void doAutoAttackOnTouch(LivingEntity var1) {
    }

    public boolean isAutoSpinAttack() {
        return ((Byte)super.entityData.get(DATA_LIVING_ENTITY_FLAGS) & 4) != 0;
    }

    @Override
    public void stopRiding(boolean var1) {
        Entity var2 = this.getVehicle();
        super.stopRiding(var1);
        if (var2 != null && var2 != this.getVehicle() && !this.level().isClientSide() && var2.valid) {
            this.dismountVehicle(var2);
        }
    }

    @Override
    public void rideTick() {
        super.rideTick();
        this.resetFallDistance();
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return this.interpolation;
    }

    @Override
    public void lerpHeadTo(float var1, int var2) {
        this.lerpYHeadRot = var1;
        this.lerpHeadSteps = var2;
    }

    public void setJumping(boolean var1) {
        this.jumping = var1;
    }

    public void onItemPickup(ItemEntity var1) {
        Entity var2 = (Entity)EntityReference.getEntity(var1.thrower, this.level()::getGlobalPlayerByUUID, Entity.class);
        if (var2 instanceof ServerPlayer) {
            CriteriaTriggers.THROWN_ITEM_PICKED_UP_BY_ENTITY.trigger((ServerPlayer)var2, var1.getItem(), this);
        }
    }

    public void take(Entity var1, int var2) {
        if (!var1.isRemoved() && !this.level().isClientSide() && (var1 instanceof ItemEntity || var1 instanceof AbstractArrow || var1 instanceof ExperienceOrb)
            )
         {
            ((ServerLevel)this.level())
                .getChunkSource()
                .sendToTrackingPlayersAndSelf(var1, new ClientboundTakeItemEntityPacket(var1.getId(), this.getId(), var2));
        }
    }

    public boolean hasLineOfSight(Entity var1) {
        return this.hasLineOfSight(var1, Block.COLLIDER, Fluid.NONE, var1.getEyeY());
    }

    public boolean hasLineOfSight(Entity var1, Block var2, Fluid var3, double var4) {
        if (var1.level() != this.level()) {
            return false;
        } else {
            Vec3 var6 = new Vec3(this.getX(), this.getEyeY(), this.getZ());
            Vec3 var7 = new Vec3(var1.getX(), var4, var1.getZ());
            double distanceSquared = var7.distanceToSqr(var6);
            if (distanceSquared > 16384.0) {
                return false;
            }
            if (distanceSquared <= 16.0 && var2 == Block.COLLIDER && var3 == Fluid.NONE && this instanceof Mob
                && !this.isMobTickDue(UlyxConfig.getPerformanceTickingEntityTicksBetweenLineOfSightUpdate())
                && this.hasClearAirBetween(var6, var7)) {
                return true;
            }
            return this.level().clip(new ClipContext(var6, var7, var2, var3, this)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
        }
    }

    // For short rays, checking a small live air volume avoids constructing a collision context
    // and tracing shapes. Include the 1e-7 endpoint extensions used by Level.fastClip.
    private boolean hasClearAirBetween(Vec3 from, Vec3 to) {
        double margin = 1.0E-5;
        int minX = Mth.floor(Math.min(from.x, to.x) - margin), maxX = Mth.floor(Math.max(from.x, to.x) + margin);
        int minY = Mth.floor(Math.min(from.y, to.y) - margin), maxY = Mth.floor(Math.max(from.y, to.y) + margin);
        int minZ = Mth.floor(Math.min(from.z, to.z) - margin), maxZ = Mth.floor(Math.max(from.z, to.z) + margin);
        return (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1) <= 12
            && this.isClearVolume(minX, minY, minZ, maxX, maxY, maxZ, true);
    }

    @Override
    public float getViewYRot(float var1) {
        return var1 == 1.0F ? this.yHeadRot : Mth.rotLerp(var1, this.yHeadRotO, this.yHeadRot);
    }

    public float getAttackAnim(float var1) {
        float var2 = this.attackAnim - this.oAttackAnim;
        if (var2 < 0.0F) {
            var2++;
        }

        return this.oAttackAnim + var2 * var1;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved() && this.collides;
    }

    @Override
    public boolean isPushable() {
        return this.isCollidable(this.level().paperConfig().collisions.fixClimbingBypassingCrammingRule);
    }

    @Override
    public boolean isCollidable(boolean var1) {
        return this.isAlive() && !this.isSpectator() && (var1 || !this.onClimbable()) && this.collides;
    }

    @Override
    public boolean canCollideWithBukkit(Entity var1) {
        return this.isPushable() && this.collides != this.collidableExemptions.contains(var1.getUUID());
    }

    @Override
    public float getYHeadRot() {
        return this.yHeadRot;
    }

    @Override
    public void setYHeadRot(float var1) {
        this.yHeadRot = var1;
    }

    @Override
    public void setYBodyRot(float var1) {
        this.yBodyRot = var1;
    }

    @Override
    public Vec3 getRelativePortalPosition(Axis var1, FoundRectangle var2) {
        return resetForwardDirectionOfRelativePortalPosition(super.getRelativePortalPosition(var1, var2));
    }

    public static Vec3 resetForwardDirectionOfRelativePortalPosition(Vec3 var0) {
        return new Vec3(var0.x, var0.y, 0.0);
    }

    public float getAbsorptionAmount() {
        return this.absorptionAmount;
    }

    public final void setAbsorptionAmount(float var1) {
        this.internalSetAbsorptionAmount(!Float.isNaN(var1) ? Mth.clamp(var1, 0.0F, this.getMaxAbsorption()) : 0.0F);
    }

    protected void internalSetAbsorptionAmount(float var1) {
        this.absorptionAmount = var1;
    }

    public void onEnterCombat() {
    }

    public void onLeaveCombat() {
    }

    protected void updateEffectVisibility() {
        this.effectsDirty = true;
    }

    public abstract HumanoidArm getMainArm();

    public boolean isUsingItem() {
        return ((Byte)super.entityData.get(DATA_LIVING_ENTITY_FLAGS) & 1) > 0;
    }

    public InteractionHand getUsedItemHand() {
        return (super.entityData.get(DATA_LIVING_ENTITY_FLAGS) & 2) > 0 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public void resyncUsingItem(ServerPlayer var1) {
        this.resendPossiblyDesyncedDataValues(List.of(DATA_LIVING_ENTITY_FLAGS), var1);
    }

    private void updatingUsingItem() {
        if (this.isUsingItem()) {
            if (ItemStack.isSameItem(this.getItemInHand(this.getUsedItemHand()), this.useItem)) {
                this.useItem = this.getItemInHand(this.getUsedItemHand());
                this.updateUsingItem(this.useItem);
            } else {
                this.stopUsingItem();
            }
        }
    }

    private @Nullable ItemEntity createItemStackToDrop(ItemStack var1, boolean var2, boolean var3) {
        if (var1.isEmpty()) {
            return null;
        } else {
            double var4 = this.getEyeY() - 0.3F;
            ItemEntity var6 = new ItemEntity(this.level(), this.getX(), var4, this.getZ(), var1);
            var6.setPickUpDelay(40);
            if (var3) {
                var6.setThrower(this);
            }

            if (var2) {
                float var7 = super.random.nextFloat() * 0.5F;
                float var8 = super.random.nextFloat() * (float) (Math.PI * 2);
                var6.setDeltaMovement(-Mth.sin(var8) * var7, 0.2F, Mth.cos(var8) * var7);
            } else {
                float var14 = 0.3F;
                float var15 = Mth.sin(this.getXRot() * (float) (Math.PI / 180.0));
                float var9 = Mth.cos(this.getXRot() * (float) (Math.PI / 180.0));
                float var10 = Mth.sin(this.getYRot() * (float) (Math.PI / 180.0));
                float var11 = Mth.cos(this.getYRot() * (float) (Math.PI / 180.0));
                float var12 = super.random.nextFloat() * (float) (Math.PI * 2);
                float var13 = 0.02F * super.random.nextFloat();
                var6.setDeltaMovement(
                    -var10 * var9 * 0.3F + Math.cos(var12) * var13,
                    -var15 * 0.3F + 0.1F + (super.random.nextFloat() - super.random.nextFloat()) * 0.1F,
                    var11 * var9 * 0.3F + Math.sin(var12) * var13
                );
            }

            return var6;
        }
    }

    protected void updateUsingItem(ItemStack var1) {
        var1.onUseTick(this.level(), this, this.getUseItemRemainingTicks());
        boolean var2 = this.useItem.has(DataComponents.FOOD)
            && this.eatStartTime != -1L
            && System.nanoTime() - this.eatStartTime > (1L + this.totalEatTimeTicks) * 50L * 1000000L;
        if ((--this.useItemRemaining == 0 || var2) && !this.level().isClientSide() && !var1.useOnRelease()) {
            this.useItemRemaining = 0;
            this.completeUsingItem();
        }
    }

    private void updateSwimAmount() {
        this.swimAmountO = this.swimAmount;
        if (this.isVisuallySwimming()) {
            this.swimAmount = Math.min(1.0F, this.swimAmount + 0.09F);
        } else {
            this.swimAmount = Math.max(0.0F, this.swimAmount - 0.09F);
        }
    }

    public void setLivingEntityFlag(int var1, boolean var2) {
        int var3 = (Byte)super.entityData.get(DATA_LIVING_ENTITY_FLAGS);
        if (var2) {
            var3 |= var1;
        } else {
            var3 &= ~var1;
        }

        super.entityData.set(DATA_LIVING_ENTITY_FLAGS, (byte)var3);
    }

    public void startUsingItem(InteractionHand var1) {
        this.startUsingItem(var1, false);
    }

    public void startUsingItem(InteractionHand var1, boolean var2) {
        ItemStack var3 = this.getItemInHand(var1);
        if (!var3.isEmpty() && !this.isUsingItem() || var2) {
            this.useItem = var3;
            this.useItemRemaining = this.totalEatTimeTicks = var3.getUseDuration(this);
            this.eatStartTime = System.nanoTime();
            if (!this.level().isClientSide()) {
                this.setLivingEntityFlag(1, true);
                this.setLivingEntityFlag(2, var1 == InteractionHand.OFF_HAND);
                this.useItem.causeUseVibration(this, GameEvent.ITEM_INTERACT_START);
                if (this.useItem.has(DataComponents.KINETIC_WEAPON)) {
                    this.recentKineticEnemies = new Object2LongOpenHashMap();
                }
            }
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> var1) {
        super.onSyncedDataUpdated(var1);
        if (SLEEPING_POS_ID.equals(var1)) {
            if (this.level().isClientSide()) {
                this.getSleepingPos().ifPresent(this::setPosToBed);
            }
        } else if (DATA_LIVING_ENTITY_FLAGS.equals(var1) && this.level().isClientSide()) {
            if (this.isUsingItem() && this.useItem.isEmpty()) {
                this.useItem = this.getItemInHand(this.getUsedItemHand());
                if (!this.useItem.isEmpty()) {
                    this.useItemRemaining = this.useItem.getUseDuration(this);
                }
            } else if (!this.isUsingItem() && !this.useItem.isEmpty()) {
                this.useItem = ItemStack.EMPTY;
                this.useItemRemaining = this.totalEatTimeTicks = 0;
                this.eatStartTime = -1L;
            }
        }
    }

    @Override
    public void lookAt(Anchor var1, Vec3 var2) {
        super.lookAt(var1, var2);
        this.yHeadRotO = this.yHeadRot;
        this.yBodyRot = this.yHeadRot;
        this.yBodyRotO = this.yBodyRot;
    }

    @Override
    public float getPreciseBodyRotation(float var1) {
        return Mth.lerp(var1, this.yBodyRotO, this.yBodyRot);
    }

    public void spawnItemParticles(ItemStack var1, int var2) {
        for (int var3 = 0; var3 < var2; var3++) {
            Vec3 var4 = new Vec3((super.random.nextFloat() - 0.5) * 0.1, super.random.nextFloat() * 0.1 + 0.1, 0.0);
            var4 = var4.xRot(-this.getXRot() * (float) (Math.PI / 180.0));
            var4 = var4.yRot(-this.getYRot() * (float) (Math.PI / 180.0));
            double var5 = -super.random.nextFloat() * 0.6 - 0.3;
            Vec3 var7 = new Vec3((super.random.nextFloat() - 0.5) * 0.3, var5, 0.6);
            var7 = var7.xRot(-this.getXRot() * (float) (Math.PI / 180.0));
            var7 = var7.yRot(-this.getYRot() * (float) (Math.PI / 180.0));
            var7 = var7.add(this.getX(), this.getEyeY(), this.getZ());
            this.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, var1), var7.x, var7.y, var7.z, var4.x, var4.y + 0.05, var4.z);
        }
    }

    public void completeUsingItem() {
        if (!this.level().isClientSide() || this.isUsingItem()) {
            InteractionHand var1 = this.getUsedItemHand();
            if (!this.useItem.equals(this.getItemInHand(var1))) {
                this.releaseUsingItem();
            } else if (!this.useItem.isEmpty() && this.isUsingItem()) {
                this.startUsingItem(this.getUsedItemHand(), true);
                PlayerItemConsumeEvent var3 = null;
                ItemStack var2;
                if (this instanceof ServerPlayer var4) {
                    org.bukkit.inventory.ItemStack var5 = CraftItemStack.asBukkitCopy(this.useItem);
                    org.bukkit.inventory.EquipmentSlot var6 = CraftEquipmentSlot.getHand(var1);
                    var3 = new PlayerItemConsumeEvent((org.bukkit.entity.Player)this.getBukkitEntity(), var5, var6);
                    this.level().getCraftServer().getPluginManager().callEvent(var3);
                    if (var3.isCancelled()) {
                        Consumable var7 = (Consumable)this.useItem.get(DataComponents.CONSUMABLE);
                        if (var7 != null) {
                            var7.cancelUsingItem(var4, this.useItem);
                        }

                        var4.containerMenu.forceHeldSlot(var1);
                        var4.getBukkitEntity().updateScaledHealth();
                        this.stopUsingItem();
                        return;
                    }

                    var2 = var5.equals(var3.getItem())
                        ? this.useItem.finishUsingItem(this.level(), this)
                        : CraftItemStack.asNMSCopy(var3.getItem()).finishUsingItem(this.level(), this);
                } else {
                    var2 = this.useItem.finishUsingItem(this.level(), this);
                }

                if (var3 != null && var3.getReplacement() != null) {
                    var2 = CraftItemStack.asNMSCopy(var3.getReplacement());
                }

                if (var2 != this.useItem) {
                    this.setItemInHand(var1, var2);
                    if (var3 != null && var3.getReplacement() != null && this instanceof ServerPlayer var8) {
                        var8.containerMenu.forceHeldSlot(var1);
                    }
                }

                this.stopUsingItem();
            }
        }
    }

    public void handleExtraItemsCreatedOnUse(ItemStack var1) {
    }

    public ItemStack getUseItem() {
        return this.useItem;
    }

    public int getUseItemRemainingTicks() {
        return this.useItemRemaining;
    }

    public int getTicksUsingItem() {
        return this.isUsingItem() ? this.useItem.getUseDuration(this) - this.getUseItemRemainingTicks() : 0;
    }

    public float getTicksUsingItem(float var1) {
        return !this.isUsingItem() ? 0.0F : this.getTicksUsingItem() + var1;
    }

    public void releaseUsingItem() {
        ItemStack var1 = this.getItemInHand(this.getUsedItemHand());
        if (!this.useItem.isEmpty() && ItemStack.isSameItem(var1, this.useItem)) {
            this.useItem = var1;
            if (this instanceof ServerPlayer) {
                new PlayerStopUsingItemEvent((org.bukkit.entity.Player)this.getBukkitEntity(), this.useItem.asBukkitMirror(), this.getTicksUsingItem())
                    .callEvent();
            }

            this.useItem.releaseUsing(this.level(), this, this.getUseItemRemainingTicks());
            if (this.useItem.useOnRelease()) {
                this.updatingUsingItem();
            }
        }

        this.stopUsingItem();
    }

    public void stopUsingItem() {
        if (!this.level().isClientSide()) {
            boolean var1 = this.isUsingItem();
            this.recentKineticEnemies = null;
            this.setLivingEntityFlag(1, false);
            if (var1) {
                this.useItem.causeUseVibration(this, GameEvent.ITEM_INTERACT_FINISH);
            }
        }

        this.useItem = ItemStack.EMPTY;
        this.useItemRemaining = this.totalEatTimeTicks = 0;
        this.eatStartTime = -1L;
    }

    public boolean isBlocking() {
        return this.getItemBlockingWith() != null;
    }

    public @Nullable ItemStack getItemBlockingWith() {
        if (!this.isUsingItem()) {
            return null;
        } else {
            BlocksAttacks var1 = (BlocksAttacks)this.useItem.get(DataComponents.BLOCKS_ATTACKS);
            if (var1 != null) {
                int var2 = this.useItem.getItem().getUseDuration(this.useItem, this) - this.useItemRemaining;
                if (var2 >= var1.blockDelayTicks()) {
                    return this.useItem;
                }
            }

            return null;
        }
    }

    @Override
    public float getBukkitYaw() {
        return this.getYHeadRot();
    }

    public HitResult getRayTrace(int var1, Fluid var2) {
        if (var1 >= 1 && var1 <= 120) {
            Vec3 var3 = new Vec3(this.getX(), this.getY() + this.getEyeHeight(), this.getZ());
            Vector var4 = this.getBukkitEntity().getLocation().getDirection().multiply(var1);
            Vec3 var5 = new Vec3(var3.x + var4.getX(), var3.y + var4.getY(), var3.z + var4.getZ());
            ClipContext var6 = new ClipContext(var3, var5, Block.OUTLINE, var2, this);
            return this.level().clip(var6);
        } else {
            throw new IllegalArgumentException("maxDistance must be between 1-120");
        }
    }

    public @Nullable EntityHitResult getTargetEntity(int var1) {
        if (var1 >= 1 && var1 <= 120) {
            Vec3 var2 = this.getEyePosition(1.0F);
            Vec3 var3 = this.getLookAngle();
            Vec3 var4 = var2.add(var3.x * var1, var3.y * var1, var3.z * var1);
            List<Entity> var5 = this.level()
                .getEntities(
                    this,
                    this.getBoundingBox().expandTowards(var3.x * var1, var3.y * var1, var3.z * var1).inflate(1.0, 1.0, 1.0),
                    EntitySelector.NO_SPECTATORS.and(Entity::isPickable)
                );
            double var6 = 0.0;
            EntityHitResult var8 = null;

            for (Entity var10 : var5) {
                double var11 = var10.getPickRadius();
                AABB var13 = var10.getBoundingBox().inflate(var11, var11, var11);
                Optional var14 = var13.clip(var2, var4);
                if (var14.isPresent()) {
                    Vec3 var15 = (Vec3)var14.get();
                    double var16 = var2.distanceToSqr(var15);
                    if (var16 < var6 || var6 == 0.0) {
                        var8 = new EntityHitResult(var10, var15);
                        var6 = var16;
                    }
                }
            }

            return var8;
        } else {
            throw new IllegalArgumentException("maxDistance must be between 1-120");
        }
    }

    public boolean isSuppressingSlidingDownLadder() {
        return this.isShiftKeyDown();
    }

    public boolean isFallFlying() {
        return this.getSharedFlag(7);
    }

    @Override
    public boolean isVisuallySwimming() {
        return super.isVisuallySwimming() || !this.isFallFlying() && this.hasPose(Pose.FALL_FLYING);
    }

    public int getFallFlyingTicks() {
        return this.fallFlyTicks;
    }

    public boolean randomTeleport(double var1, double var3, double var5, boolean var7) {
        return this.randomTeleport(var1, var3, var5, var7, TeleportCause.UNKNOWN).orElse(false);
    }

    public Optional<Boolean> randomTeleport(double var1, double var3, double var5, boolean var7, TeleportCause var8) {
        double var9 = this.getX();
        double var11 = this.getY();
        double var13 = this.getZ();
        double var15 = var3;
        boolean var17 = false;
        BlockPos var18 = BlockPos.containing(var1, var3, var5);
        Level var19 = this.level();
        if (var19.hasChunkAt(var18)) {
            boolean var20 = false;

            while (!var20 && var18.getY() > var19.getMinY()) {
                BlockPos var21 = var18.below();
                BlockState var22 = var19.getBlockState(var21);
                if (var22.blocksMotion()) {
                    var20 = true;
                } else {
                    var15--;
                    var18 = var21;
                }
            }

            if (var20) {
                this.setPos(var1, var15, var5);
                if (var19.noCollision(this) && !var19.containsAnyLiquid(this.getBoundingBox())) {
                    var17 = true;
                }

                this.setPos(var9, var11, var13);
                if (var17) {
                    if (!(this instanceof ServerPlayer)) {
                        EntityTeleportEvent var24 = new EntityTeleportEvent(
                            this.getBukkitEntity(),
                            new Location(this.level().getWorld(), var9, var11, var13),
                            new Location(this.level().getWorld(), var1, var15, var5)
                        );
                        this.level().getCraftServer().getPluginManager().callEvent(var24);
                        if (var24.isCancelled() || var24.getTo() == null) {
                            return Optional.empty();
                        }

                        Location var25 = var24.getTo();
                        this.teleportTo(var25.getX(), var25.getY(), var25.getZ());
                    } else if (!((ServerPlayer)this).connection.teleport(var1, var15, var5, this.getYRot(), this.getXRot(), var8)) {
                        return Optional.empty();
                    }
                }
            }
        }

        if (!var17) {
            return Optional.of(false);
        } else {
            if (var7) {
                var19.broadcastEntityEvent(this, (byte)46);
            }

            if (this instanceof PathfinderMob var23) {
                var23.getNavigation().stop();
            }

            return Optional.of(true);
        }
    }

    public boolean isAffectedByPotions() {
        return !this.isDeadOrDying();
    }

    public boolean attackable() {
        return true;
    }

    public void setRecordPlayingNearby(BlockPos var1, boolean var2) {
    }

    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    public final EntityDimensions getDimensions(Pose var1) {
        return var1 == Pose.SLEEPING ? SLEEPING_DIMENSIONS : this.getDefaultDimensions(var1).scale(this.getScale());
    }

    protected EntityDimensions getDefaultDimensions(Pose var1) {
        return this.getType().getDimensions().scale(this.getAgeScale());
    }

    public ImmutableList<Pose> getDismountPoses() {
        return ImmutableList.of(Pose.STANDING);
    }

    public AABB getLocalBoundsForPose(Pose var1) {
        EntityDimensions var2 = this.getDimensions(var1);
        return new AABB(-var2.width() / 2.0F, 0.0, -var2.width() / 2.0F, var2.width() / 2.0F, var2.height(), var2.width() / 2.0F);
    }

    protected boolean wouldNotSuffocateAtTargetPose(Pose var1) {
        AABB var2 = this.getDimensions(var1).makeBoundingBox(this.position());
        return this.level().noBlockCollision(this, var2);
    }

    @Override
    public boolean canUsePortal(boolean var1) {
        return super.canUsePortal(var1) && !this.isSleeping();
    }

    public Optional<BlockPos> getSleepingPos() {
        return (Optional<BlockPos>)super.entityData.get(SLEEPING_POS_ID);
    }

    public void setSleepingPos(BlockPos var1) {
        super.entityData.set(SLEEPING_POS_ID, Optional.of(var1));
    }

    public void clearSleepingPos() {
        super.entityData.set(SLEEPING_POS_ID, Optional.empty());
    }

    public boolean isSleeping() {
        return this.getSleepingPos().isPresent();
    }

    public void startSleeping(BlockPos var1) {
        if (this.isPassenger()) {
            this.stopRiding();
        }

        BlockState var2 = this.level().getBlockState(var1);
        if (var2.getBlock() instanceof BedBlock) {
            this.level().setBlock(var1, (BlockState)var2.setValue(BedBlock.OCCUPIED, true), 3);
        }

        this.setPose(Pose.SLEEPING);
        this.setPosToBed(var1);
        this.setSleepingPos(var1);
        this.setDeltaMovement(Vec3.ZERO);
        super.needsSync = true;
    }

    private void setPosToBed(BlockPos var1) {
        this.setPos(var1.getX() + 0.5, var1.getY() + 0.6875, var1.getZ() + 0.5);
    }

    private boolean checkBedExists() {
        return this.getSleepingPos().map(var1 -> this.level().getBlockState(var1).getBlock() instanceof BedBlock).orElse(false);
    }

    public void stopSleeping() {
        this.getSleepingPos().filter(this.level()::hasChunkAt).ifPresent(var1x -> {
            BlockState var2 = this.level().getBlockState(var1x);
            if (var2.getBlock() instanceof BedBlock) {
                Direction var3 = (Direction)var2.getValue(HorizontalDirectionalBlock.FACING);
                this.level().setBlock(var1x, (BlockState)var2.setValue(BedBlock.OCCUPIED, false), 3);
                Vec3 var4 = BedBlock.findStandUpPosition(this.getType(), this.level(), var1x, var3, this.getYRot()).orElseGet(() -> {
                    BlockPos var1xx = var1x.above();
                    return new Vec3(var1xx.getX() + 0.5, var1xx.getY() + 0.1, var1xx.getZ() + 0.5);
                });
                Vec3 var5 = Vec3.atBottomCenterOf(var1x).subtract(var4).normalize();
                float var6 = (float)Mth.wrapDegrees(Mth.atan2(var5.z, var5.x) * 180.0 / (float) Math.PI - 90.0);
                this.setPos(var4.x, var4.y, var4.z);
                this.setYRot(var6);
                this.setXRot(0.0F);
            }
        });
        Vec3 var1 = this.position();
        this.setPose(Pose.STANDING);
        this.setPos(var1.x, var1.y, var1.z);
        this.clearSleepingPos();
    }

    public @Nullable Direction getBedOrientation() {
        BlockPos var1 = this.getSleepingPos().orElse(null);
        return var1 != null ? BedBlock.getBedOrientation(this.level(), var1) : null;
    }

    @Override
    public boolean isInWall() {
        return !this.isSleeping() && super.isInWall();
    }

    public ItemStack getProjectile(ItemStack var1) {
        return ItemStack.EMPTY;
    }

    public static byte entityEventForEquipmentBreak(EquipmentSlot var0) {
        return switch (var0) {
            case MAINHAND -> 47;
            case OFFHAND -> 48;
            case HEAD -> 49;
            case CHEST -> 50;
            case FEET -> 52;
            case LEGS -> 51;
            case BODY -> 65;
            case SADDLE -> 68;
            default -> throw new MatchException(null, null);
        };
    }

    public void onEquippedItemBroken(net.minecraft.world.item.Item var1, EquipmentSlot var2) {
        this.level().broadcastEntityEvent(this, entityEventForEquipmentBreak(var2));
        this.stopLocationBasedEffects(this.getItemBySlot(var2), var2, this.attributes);
    }

    private void stopLocationBasedEffects(ItemStack var1, EquipmentSlot var2, AttributeMap var3) {
        var1.forEachModifier(var2, (var1x, var2x) -> {
            AttributeInstance var3x = var3.getInstance(var1x);
            if (var3x != null) {
                var3x.removeModifier(var2x);
            }
        });
        EnchantmentHelper.stopLocationBasedEffects(var1, this, var2);
    }

    public final boolean canEquipWithDispenser(ItemStack var1) {
        if (this.isAlive() && !this.isSpectator()) {
            Equippable var2 = (Equippable)var1.get(DataComponents.EQUIPPABLE);
            if (var2 != null && var2.dispensable()) {
                EquipmentSlot var3 = var2.slot();
                return this.canUseSlot(var3)
                    && var2.canBeEquippedBy(this.getType())
                    && this.getItemBySlot(var3).isEmpty()
                    && this.canDispenserEquipIntoSlot(var3);
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    protected boolean canDispenserEquipIntoSlot(EquipmentSlot var1) {
        return true;
    }

    public final EquipmentSlot getEquipmentSlotForItem(ItemStack var1) {
        Equippable var2 = (Equippable)var1.get(DataComponents.EQUIPPABLE);
        return var2 != null && this.canUseSlot(var2.slot()) ? var2.slot() : EquipmentSlot.MAINHAND;
    }

    public final boolean isEquippableInSlot(ItemStack var1, EquipmentSlot var2) {
        Equippable var3 = (Equippable)var1.get(DataComponents.EQUIPPABLE);
        return var3 == null
            ? var2 == EquipmentSlot.MAINHAND && this.canUseSlot(EquipmentSlot.MAINHAND)
            : var2 == var3.slot() && this.canUseSlot(var3.slot()) && var3.canBeEquippedBy(this.getType());
    }

    private static SlotAccess createEquipmentSlotAccess(LivingEntity var0, EquipmentSlot var1) {
        return var1 != EquipmentSlot.HEAD && var1 != EquipmentSlot.MAINHAND && var1 != EquipmentSlot.OFFHAND
            ? SlotAccess.forEquipmentSlot(var0, var1, var2 -> var2.isEmpty() || var0.getEquipmentSlotForItem(var2) == var1)
            : SlotAccess.forEquipmentSlot(var0, var1);
    }

    private static @Nullable EquipmentSlot getEquipmentSlot(int var0) {
        if (var0 == 100 + EquipmentSlot.HEAD.getIndex()) {
            return EquipmentSlot.HEAD;
        } else if (var0 == 100 + EquipmentSlot.CHEST.getIndex()) {
            return EquipmentSlot.CHEST;
        } else if (var0 == 100 + EquipmentSlot.LEGS.getIndex()) {
            return EquipmentSlot.LEGS;
        } else if (var0 == 100 + EquipmentSlot.FEET.getIndex()) {
            return EquipmentSlot.FEET;
        } else if (var0 == 98) {
            return EquipmentSlot.MAINHAND;
        } else if (var0 == 99) {
            return EquipmentSlot.OFFHAND;
        } else if (var0 == 105) {
            return EquipmentSlot.BODY;
        } else {
            return var0 == 106 ? EquipmentSlot.SADDLE : null;
        }
    }

    @Override
    public @Nullable SlotAccess getSlot(int var1) {
        EquipmentSlot var2 = getEquipmentSlot(var1);
        return var2 != null ? createEquipmentSlotAccess(this, var2) : super.getSlot(var1);
    }

    @Override
    public boolean canFreeze() {
        if (this.isSpectator()) {
            return false;
        } else {
            for (EquipmentSlot var2 : EquipmentSlotGroup.ARMOR) {
                if (this.getItemBySlot(var2).is(ItemTags.FREEZE_IMMUNE_WEARABLES)) {
                    return false;
                }
            }

            return super.canFreeze();
        }
    }

    @Override
    public boolean isCurrentlyGlowing() {
        return !this.level().isClientSide() && this.hasEffect(MobEffects.GLOWING) || super.isCurrentlyGlowing();
    }

    @Override
    public float getVisualRotationYInDegrees() {
        return this.yBodyRot;
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket var1) {
        double var2 = var1.getX();
        double var4 = var1.getY();
        double var6 = var1.getZ();
        float var8 = var1.getYRot();
        float var9 = var1.getXRot();
        this.syncPacketPositionCodec(var2, var4, var6);
        this.yBodyRot = var1.getYHeadRot();
        this.yHeadRot = var1.getYHeadRot();
        this.yBodyRotO = this.yBodyRot;
        this.yHeadRotO = this.yHeadRot;
        this.setId(var1.getId());
        this.setUUID(var1.getUUID());
        this.absSnapTo(var2, var4, var6, var8, var9);
        this.setDeltaMovement(var1.getMovement());
    }

    public float getSecondsToDisableBlocking() {
        ItemStack var1 = this.getWeaponItem();
        Weapon var2 = (Weapon)var1.get(DataComponents.WEAPON);
        return var2 != null && var1 == this.getActiveItem() ? var2.disableBlockingForSeconds() : 0.0F;
    }

    @Override
    public float maxUpStep() {
        float var1 = (float)this.getAttributeValue(Attributes.STEP_HEIGHT);
        return this.getControllingPassenger() instanceof Player ? Math.max(var1, 1.0F) : var1;
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity var1) {
        return this.position().add(this.getPassengerAttachmentPoint(var1, this.getDimensions(this.getPose()), this.getScale() * this.getAgeScale()));
    }

    protected void lerpHeadRotationStep(int var1, double var2) {
        this.yHeadRot = (float)Mth.rotLerp(1.0 / var1, this.yHeadRot, var2);
    }

    @Override
    public void igniteForTicks(int var1) {
        super.igniteForTicks(Mth.ceil(var1 * this.getAttributeValue(Attributes.BURNING_TIME)));
    }

    public boolean hasInfiniteMaterials() {
        return false;
    }

    public boolean isInvulnerableTo(ServerLevel var1, DamageSource var2) {
        return this.isInvulnerableToBase(var2) || EnchantmentHelper.isImmuneToDamage(var1, this, var2);
    }

    public static boolean canGlideUsing(ItemStack var0, EquipmentSlot var1) {
        if (!var0.has(DataComponents.GLIDER)) {
            return false;
        } else {
            Equippable var2 = (Equippable)var0.get(DataComponents.EQUIPPABLE);
            return var2 != null && var1 == var2.slot() && !var0.nextDamageWillBreak();
        }
    }

    @VisibleForTesting
    public int getLastHurtByPlayerMemoryTime() {
        return this.lastHurtByPlayerMemoryTime;
    }

    public boolean isTransmittingWaypoint() {
        return this.getAttributeValue(Attributes.WAYPOINT_TRANSMIT_RANGE) > 0.0;
    }

    public Optional<Connection> makeWaypointConnectionWith(ServerPlayer var1) {
        if (super.firstTick || var1 == this) {
            return Optional.empty();
        } else if (WaypointTransmitter.doesSourceIgnoreReceiver(this, var1)) {
            return Optional.empty();
        } else {
            Icon var2 = this.locatorBarIcon.cloneAndAssignStyle(this);
            if (WaypointTransmitter.isReallyFar(this, var1)) {
                return Optional.of(new EntityAzimuthConnection(this, var2, var1));
            } else {
                return !WaypointTransmitter.isChunkVisible(this.chunkPosition(), var1)
                    ? Optional.of(new EntityChunkConnection(this, var2, var1))
                    : Optional.of(new EntityBlockConnection(this, var2, var1));
            }
        }
    }

    public Icon waypointIcon() {
        return this.locatorBarIcon;
    }

    @Override
    protected void checkFallDamage(double var1, boolean var3, BlockState var4, BlockPos var5) {
        if (!this.isInWater()) {
            this.updateInWaterStateAndDoWaterCurrentPushing();
        }

        if (this.level() instanceof ServerLevel var6 && var3 && super.fallDistance > 0.0) {
            this.onChangedBlock(var6, var5);
            double var22 = Math.max(0, Mth.floor(this.calculateFallPower(super.fallDistance)));
            if (var22 > 0.0 && !var4.isAir()) {
                double var9 = this.getX();
                double var11 = this.getY();
                double var13 = this.getZ();
                BlockPos var15 = this.blockPosition();
                if (var5.getX() != var15.getX() || var5.getZ() != var15.getZ()) {
                    double var16 = var9 - var5.getX() - 0.5;
                    double var18 = var13 - var5.getZ() - 0.5;
                    double var20 = Math.max(Math.abs(var16), Math.abs(var18));
                    var9 = var5.getX() + 0.5 + var16 / var20 * 0.5;
                    var13 = var5.getZ() + 0.5 + var18 / var20 * 0.5;
                }

                double var23 = Math.min(0.2F + var22 / 15.0, 2.5);
                int var24 = (int)(150.0 * var23);
                if (!UlyxConfig.isParticlesDisableFallParticles() && this instanceof ServerPlayer) {
                    var6.sendParticlesSource(
                        (ServerPlayer)this, new BlockParticleOption(ParticleTypes.BLOCK, var4), false, false, var9, var11, var13, var24, 0.0, 0.0, 0.0, 0.15F
                    );
                } else if (!UlyxConfig.isParticlesDisableFallParticles()) {
                    var6.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, var4), var9, var11, var13, var24, 0.0, 0.0, 0.0, 0.15F);
                }
            }
        }

        super.checkFallDamage(var1, var3, var4, var5);
        if (var3) {
            this.lastClimbablePos = Optional.empty();
        }
    }

    @Override
    public void baseTick() {
        this.oAttackAnim = this.attackAnim;
        if (super.firstTick) {
            this.getSleepingPos().ifPresent(this::setPosToBed);
        }

        if (this.level() instanceof ServerLevel var1) {
            EnchantmentHelper.tickEffects(var1, this);
        }

        super.baseTick();
        ProfilerFiller var8 = Profiler.get();
        var8.push("livingEntityBaseTick");
        if (this.isAlive() && this.level() instanceof ServerLevel var9) {
            boolean var11 = this instanceof Player;
            if (!UlyxConfig.isBehaviorDisableEntitySuffocationCheck() && this.shouldCheckForSuffocation() && this.isInWall()) {
                this.hurtServer(var9, this.damageSources().inWall(), 1.0F);
            } else if (!UlyxConfig.isBehaviorDisableEntityWorldBorderDamageCheck() && var11 && !var9.getWorldBorder().isWithinBounds(this.getBoundingBox())) {
                double var4 = var9.getWorldBorder().getDistanceToBorder(this) + var9.getWorldBorder().getSafeZone();
                if (var4 < 0.0) {
                    double var6 = var9.getWorldBorder().getDamagePerBlock();
                    if (var6 > 0.0) {
                        this.hurtServer(var9, this.damageSources().outOfBorder(), Math.max(1, Mth.floor(-var4 * var6)));
                    }
                }
            }

            if (this.isEyeInFluid(FluidTags.WATER)
                && !var9.getBlockState(BlockPos.containing(this.getX(), this.getEyeY(), this.getZ())).is(Blocks.BUBBLE_COLUMN)) {
                boolean var12 = !this.canBreatheUnderwater()
                    && !MobEffectUtil.hasWaterBreathing(this)
                    && (!var11 || !((Player)this).getAbilities().invulnerable);
                if (var12) {
                    this.setAirSupply(this.decreaseAirSupply(this.getAirSupply()));
                    if (this.shouldTakeDrowningDamage()) {
                        this.setAirSupply(0);
                        var9.broadcastEntityEvent(this, (byte)67);
                        this.hurtServer(var9, this.damageSources().drown(), 2.0F);
                    }
                } else if (this.getAirSupply() < this.getMaxAirSupply() && MobEffectUtil.shouldEffectsRefillAirsupply(this)) {
                    this.setAirSupply(this.increaseAirSupply(this.getAirSupply()));
                }

                if (this.isPassenger() && this.getVehicle() != null && this.getVehicle().dismountsUnderwater()) {
                    this.stopRiding();
                }
            } else if (this.getAirSupply() < this.getMaxAirSupply()) {
                this.setAirSupply(this.increaseAirSupply(this.getAirSupply()));
            }

            BlockPos var13 = this.blockPosition();
            if (!Objects.equal(this.lastPos, var13)) {
                this.lastPos = var13;
                this.onChangedBlock(var9, var13);
            }
        }

        if (this.hurtTime > 0) {
            this.hurtTime--;
        }

        if (super.invulnerableTime > 0 && !(this instanceof ServerPlayer)) {
            super.invulnerableTime--;
        }

        if (this.isDeadOrDying() && this.level().shouldTickDeath(this)) {
            this.tickDeath();
        }

        if (this.lastHurtByPlayerMemoryTime > 0) {
            this.lastHurtByPlayerMemoryTime--;
        } else {
            this.lastHurtByPlayer = null;
        }

        if (this.lastHurtMob != null && !this.lastHurtMob.isAlive()) {
            this.lastHurtMob = null;
        }

        LivingEntity var10 = this.getLastHurtByMob();
        if (var10 != null) {
            if (!var10.isAlive()) {
                this.setLastHurtByMob(null);
            } else if (super.tickCount - this.lastHurtByMobTimestamp > 100) {
                this.setLastHurtByMob(null);
            }
        }

        this.tickEffects();
        this.yHeadRotO = this.yHeadRot;
        this.yBodyRotO = this.yBodyRot;
        super.yRotO = this.getYRot();
        super.xRotO = this.getXRot();
        var8.pop();
    }

    public boolean couldPossiblyBeHurt(float var1) {
        return !(super.invulnerableTime > this.invulnerableDuration / 2.0F) || !(var1 <= this.lastHurt);
    }

    public boolean shouldCheckForSuffocation() {
        boolean optimized = PufferfishConfig.isEnableSuffocationOptimization();
        int interval = UlyxConfig.getPerformanceTickingEntityTicksBetweenSuffocation();
        if (interval <= 1 || !(this instanceof Mob)) {
            return !optimized || super.tickCount % 10 == 0 && this.couldPossiblyBeHurt(1.0F);
        }

        // Use one phase: intersecting staggered ticks with tickCount % 10 can starve some mobs.
        return this.isMobTickDue(optimized ? Math.max(10, interval) : interval) && (!optimized || this.couldPossiblyBeHurt(1.0F));
    }

    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= 20 && !this.level().isClientSide() && !this.isRemoved()) {
            if (!UlyxConfig.isParticlesDisableDeathParticles()) {
                this.level().broadcastEntityEvent(this, (byte)60);
            }

            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel var1, DamageSource var2, float var3) {
        if (this.isInvulnerableTo(var1, var2)) {
            return false;
        } else if (this.isRemoved() || this.dead || this.getHealth() <= 0.0F) {
            return false;
        } else if (var2.is(DamageTypeTags.IS_FIRE) && this.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return false;
        } else {
            if (this.isSleeping()) {
                this.stopSleeping();
            }

            this.noActionTime = 0;
            if (var3 < 0.0F) {
                var3 = 0.0F;
            }

            ItemStack var4 = this.getUseItem();
            float var5 = var3;
            float var6 = UlyxConfig.isCombatDisableShieldEffectiveness() ? 0.0F : this.applyItemBlocking(var1, var2, var3, true);
            boolean var7 = var6 > 0.0F;
            if (Float.isNaN(var3) || Float.isInfinite(var3)) {
                var3 = Float.MAX_VALUE;
            }

            boolean var9 = true;
            if (super.invulnerableTime > this.invulnerableDuration / 2.0F && !var2.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
                if (var3 <= this.lastHurt) {
                    return false;
                }

                EntityDamageEvent var18 = this.handleEntityDamage(var2, var3, this.lastHurt);
                var3 = this.computeAmountFromEntityDamageEvent(var18);
                if (!this.actuallyHurt(var1, var2, (float)var18.getFinalDamage(), var18)) {
                    return false;
                }

                if (this instanceof ServerPlayer && var18.getDamage() == 0.0 && var5 == 0.0F) {
                    return false;
                }

                this.lastHurt = var3;
                var9 = false;
            } else {
                EntityDamageEvent var8 = this.handleEntityDamage(var2, var3, 0.0F);
                var3 = this.computeAmountFromEntityDamageEvent(var8);
                if (!this.actuallyHurt(var1, var2, (float)var8.getFinalDamage(), var8)) {
                    return false;
                }

                if (this instanceof ServerPlayer && var8.getDamage() == 0.0 && var5 == 0.0F) {
                    return false;
                }

                this.lastHurt = var3;
                super.invulnerableTime = this.invulnerableDuration;
                this.hurtDuration = 10;
                this.hurtTime = this.hurtDuration;
            }

            this.resolveMobResponsibleForDamage(var2);
            this.resolvePlayerResponsibleForDamage(var2);
            if (var9) {
                BlocksAttacks var10 = (BlocksAttacks)var4.get(DataComponents.BLOCKS_ATTACKS);
                if (var7 && var10 != null) {
                    var10.onBlocked(var1, this);
                } else {
                    var1.broadcastDamageEvent(this, var2);
                }

                if (!var2.is(DamageTypeTags.NO_IMPACT) && !var7) {
                    this.markHurt();
                }

                if (!var2.is(DamageTypeTags.NO_KNOCKBACK)) {
                    double var11 = 0.0;
                    double var13 = 0.0;
                    if (var2.getDirectEntity() instanceof Projectile var15) {
                        DoubleDoubleImmutablePair var24 = var15.calculateHorizontalHurtKnockbackDirection(this, var2);
                        var11 = -var24.leftDouble();
                        var13 = -var24.rightDouble();
                    } else if (var2.getSourcePosition() != null) {
                        var11 = var2.getSourcePosition().x() - this.getX();
                        var13 = var2.getSourcePosition().z() - this.getZ();
                    }

                    if (Math.abs(var11) > 200.0) {
                        var11 = Math.random() - Math.random();
                    }

                    if (Math.abs(var13) > 200.0) {
                        var13 = Math.random() - Math.random();
                    }

                    this.knockback(
                        0.4F,
                        var11,
                        var13,
                        var2.getDirectEntity(),
                        var2.getDirectEntity() == null
                            ? io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.DAMAGE
                            : io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.ENTITY_ATTACK
                    );
                    if (!var7) {
                        this.indicateDamage(var11, var13);
                    }
                }
            }

            if (this.isDeadOrDying()) {
                if (!this.checkTotemDeathProtection(var2)) {
                    this.silentDeath = !var9;
                    this.die(var2);
                    this.silentDeath = false;
                }
            } else if (var9) {
                this.playHurtSound(var2);
                this.playSecondaryHurtSound(var2);
            }

            boolean var19 = !var7;
            if (var19) {
                this.lastDamageSource = var2;
                this.lastDamageStamp = this.level().getGameTime();

                for (MobEffectInstance var12 : this.getActiveEffects()) {
                    var12.onMobHurt(var1, this, var2, var3);
                }
            }

            if (this instanceof ServerPlayer var21) {
                CriteriaTriggers.ENTITY_HURT_PLAYER.trigger(var21, var2, var5, var3, var7);
                if (var6 > 0.0F && var6 < 3.4028235E37F) {
                    var21.awardStat(Stats.DAMAGE_BLOCKED_BY_SHIELD, Math.round(var6 * 10.0F));
                }
            }

            if (var2.getEntity() instanceof ServerPlayer var22) {
                CriteriaTriggers.PLAYER_HURT_ENTITY.trigger(var22, this, var2, var5, var3, var7);
            }

            return var19;
        }
    }

    public boolean canBlockAttack(DamageSource var1, float var2) {
        if (var2 <= 0.0F) {
            return false;
        } else if (this.isLegacySwordBlocking()) {
            return true;
        } else {
            ItemStack var3 = this.getItemBlockingWith();
            if (var3 == null) {
                return false;
            } else {
                BlocksAttacks var4 = (BlocksAttacks)var3.get(DataComponents.BLOCKS_ATTACKS);
                return var4 != null && !var4.bypassedBy().<Boolean>map(var1::is).orElse(false)
                    ? !(var1.getDirectEntity() instanceof AbstractArrow var5 && var5.getPierceLevel() > 0)
                    : false;
            }
        }
    }

    private boolean isLegacySwordBlocking() {
        if (!UlyxConfig.isCombatImitateSwordBlocking()) {
            return false;
        } else {
            ItemStack var1 = ItemStack.EMPTY;
            if (this.isUsingItem()) {
                var1 = this.getUseItem();
            } else if (this instanceof Player var2 && var2.isShiftKeyDown()) {
                var1 = this.getMainHandItem();
            }

            if (var1.isEmpty()) {
                return false;
            } else {
                String var4 = BuiltInRegistries.ITEM.getKey(var1.getItem()).getPath();
                return var4.endsWith("_sword");
            }
        }
    }

    public float resolveBlockedDamage(DamageSource var1, float var2) {
        if (this.isLegacySwordBlocking()) {
            return var2 * 0.5F;
        } else {
            Vec3 var3 = var1.getSourcePosition();
            double var4;
            if (var3 != null) {
                Vec3 var6 = this.calculateViewVector(0.0F, this.getYHeadRot());
                Vec3 var7 = var3.subtract(this.position());
                var7 = new Vec3(var7.x, 0.0, var7.z).normalize();
                var4 = Math.acos(var7.dot(var6));
            } else {
                var4 = (float) Math.PI;
            }

            ItemStack var8 = this.getItemBlockingWith();
            if (var8 == null) {
                return 0.0F;
            } else {
                BlocksAttacks var10 = (BlocksAttacks)var8.get(DataComponents.BLOCKS_ATTACKS);
                return var10 == null ? 0.0F : var10.resolveBlockedDamage(var1, var2, var4);
            }
        }
    }

    public void blockingItemEffects(ServerLevel var1, DamageSource var2, float var3) {
        if (!this.isLegacySwordBlocking()) {
            ItemStack var4 = this.getItemBlockingWith();
            if (var4 != null) {
                BlocksAttacks var5 = (BlocksAttacks)var4.get(DataComponents.BLOCKS_ATTACKS);
                if (var5 != null) {
                    var5.hurtBlockingItem(this.level(), var4, this, this.getUsedItemHand(), var3);
                    if (var3 > 0.0F
                        && !var2.is(DamageTypeTags.IS_PROJECTILE)
                        && var2.getDirectEntity() instanceof LivingEntity var6
                        && var6.distanceToSqr(this) <= Mth.square(200.0)) {
                        this.blockUsingItem(var1, var6);
                    }
                }
            }
        }
    }

    public void knockback(double var1, double var3, double var5, @Nullable Entity var7, io.papermc.paper.event.entity.EntityKnockbackEvent.Cause var8) {
        double var9 = this.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (UlyxConfig.isCombatDisableNetheriteKnockbackResistance()
            && (
                this.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET)
                    || this.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
                    || this.getItemBySlot(EquipmentSlot.LEGS).is(Items.NETHERITE_LEGGINGS)
                    || this.getItemBySlot(EquipmentSlot.FEET).is(Items.NETHERITE_BOOTS)
            )) {
            var9 = 0.0;
        }

        var1 *= 1.0 - var9;
        Vec3 var11 = this.getDeltaMovement();

        while (var3 * var3 + var5 * var5 < 1.0E-5F) {
            var3 = (super.random.nextDouble() - super.random.nextDouble()) * 0.01;
            var5 = (super.random.nextDouble() - super.random.nextDouble()) * 0.01;
        }

        Vec3 var12 = new Vec3(var3, 0.0, var5).normalize().scale(var1);
        this.setDeltaMovement(var11.x / 2.0 - var12.x, this.onGround() ? Math.min(0.4, var11.y / 2.0 + var1) : var11.y, var11.z / 2.0 - var12.z);
    }

    public void aiStep() {
        if (this.noJumpDelay > 0) {
            this.noJumpDelay--;
        }

        if (this.isInterpolating()) {
            this.getInterpolation().interpolate();
        } else if (!this.canSimulateMovement()) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.98));
        }

        if (this.lerpHeadSteps > 0) {
            this.lerpHeadRotationStep(this.lerpHeadSteps, this.lerpYHeadRot);
            this.lerpHeadSteps--;
        }

        this.equipment.tick(this);
        Vec3 var1 = this.getDeltaMovement();
        double var2 = var1.x;
        double var4 = var1.y;
        double var6 = var1.z;
        if (this.getType().equals(EntityType.PLAYER)) {
            if (var1.horizontalDistanceSqr() < 9.0E-6) {
                var2 = 0.0;
                var6 = 0.0;
            }
        } else {
            if (Math.abs(var1.x) < 0.003) {
                var2 = 0.0;
            }

            if (Math.abs(var1.z) < 0.003) {
                var6 = 0.0;
            }
        }

        if (Math.abs(var1.y) < 0.003) {
            var4 = 0.0;
        }

        this.setDeltaMovement(var2, var4, var6);
        ProfilerFiller var8 = Profiler.get();
        var8.push("ai");
        this.applyInput();
        if (this.isImmobile()) {
            this.jumping = false;
            this.xxa = 0.0F;
            this.zza = 0.0F;
        } else if (this.isEffectiveAi() && !this.level().isClientSide()) {
            var8.push("newAi");
            this.serverAiStep();
            var8.pop();
        }

        var8.pop();
        var8.push("jump");
        if (this.jumping && this.isAffectedByFluids()) {
            double var9;
            if (this.isInLava()) {
                var9 = this.getFluidHeight(FluidTags.LAVA);
            } else {
                var9 = this.getFluidHeight(FluidTags.WATER);
            }

            boolean var11 = this.isInWater() && var9 > 0.0;
            double var12 = this.getFluidJumpThreshold();
            if (!var11 || this.onGround() && !(var9 > var12)) {
                if (!this.isInLava() || this.onGround() && !(var9 > var12)) {
                    if ((this.onGround() || var11 && var9 <= var12) && this.noJumpDelay == 0) {
                        if (new EntityJumpEvent(this.getBukkitLivingEntity()).callEvent()) {
                            this.jumpFromGround();
                            this.noJumpDelay = 10;
                        } else {
                            this.setJumping(false);
                        }
                    }
                } else {
                    this.jumpInLiquid(FluidTags.LAVA);
                }
            } else {
                this.jumpInLiquid(FluidTags.WATER);
            }
        } else {
            this.noJumpDelay = 0;
        }

        var8.pop();
        var8.push("travel");
        if (this.isFallFlying()) {
            this.updateFallFlying();
        }

        AABB var14 = this.getBoundingBox();
        Vec3 var10 = new Vec3(this.xxa, this.yya, this.zza);
        if (this.hasEffect(MobEffects.SLOW_FALLING) || this.hasEffect(MobEffects.LEVITATION)) {
            this.resetFallDistance();
        }

        if (this.getControllingPassenger() instanceof Player var15 && this.isAlive()) {
            this.travelRidden(var15, var10);
        } else if (this.canSimulateMovement() && this.isEffectiveAi()) {
            this.travel(var10);
        }

        if (!this.level().isClientSide() || this.isLocalInstanceAuthoritative()) {
            this.applyEffectsFromBlocks();
        }

        if (this.level().isClientSide()) {
            this.calculateEntityAnimation(this instanceof FlyingAnimal);
        }

        var8.pop();
        if (this.level() instanceof ServerLevel var16) {
            var8.push("freezing");
            if ((!super.isInPowderSnow || !this.canFreeze()) && !super.freezeLocked) {
                this.setTicksFrozen(Math.max(0, this.getTicksFrozen() - 2));
            }

            this.removeFrost();
            this.tryAddFrost();
            if (super.tickCount % 40 == 0 && this.isFullyFrozen() && this.canFreeze()) {
                this.hurtServer(var16, this.damageSources().freeze(), 1.0F);
            }

            var8.pop();
        }

        var8.push("push");
        if (this.autoSpinAttackTicks > 0) {
            this.autoSpinAttackTicks--;
            this.checkAutoSpinAttack(var14, this.getBoundingBox());
        }

        if (this.isMobTickDue(UlyxConfig.getPerformanceTickingEntityTicksBetweenCollisions())) {
            this.pushEntities();
        }
        var8.pop();
        if (((ServerLevel)this.level()).hasEntityMoveEvent
            && !(this instanceof Player)
            && (super.xo != this.getX() || super.yo != this.getY() || super.zo != this.getZ() || super.yRotO != this.getYRot() || super.xRotO != this.getXRot())
            )
         {
            Location var17 = new Location(this.level().getWorld(), super.xo, super.yo, super.zo, super.yRotO, super.xRotO);
            Location var21 = new Location(this.level().getWorld(), this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot());
            EntityMoveEvent var13 = new EntityMoveEvent(this.getBukkitLivingEntity(), var17, var21.clone());
            if (!var13.callEvent()) {
                this.absSnapTo(var17.getX(), var17.getY(), var17.getZ(), var17.getYaw(), var17.getPitch());
            } else if (!var21.equals(var13.getTo())) {
                this.absSnapTo(var13.getTo().getX(), var13.getTo().getY(), var13.getTo().getZ(), var13.getTo().getYaw(), var13.getTo().getPitch());
            }
        }

        if (this.level() instanceof ServerLevel var18
            && (this.isSensitiveToWater() || UlyxConfig.isWaterSensitiveEntity(BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()).getPath()))
            && this.isInWaterOrRain()) {
            this.hurtServer(var18, this.damageSources().drown(), 1.0F);
        }
    }

    protected void pushEntities() {
        if (!UlyxConfig.isBehaviorDisableEntityCollisions() && this.isPushable()) {
            PlayerTeam var1 = this.getTeam();
            if (var1 == null || var1.getCollisionRule() != CollisionRule.NEVER) {
                int var2 = (Integer)((ServerLevel)this.level()).getGameRules().get(GameRules.MAX_ENTITY_CRAMMING);
                if (var2 > 0 || this.level().paperConfig().collisions.maxEntityCollisions > 0) {
                    List<Entity> var3 = this.level().getPushableEntities(this, this.getBoundingBox());
                    if (!var3.isEmpty()) {
                        if (this.level() instanceof ServerLevel var4 && var2 > 0 && var3.size() > var2 - 1 && super.random.nextInt(4) == 0) {
                            int var9 = 0;

                            for (Entity var7 : var3) {
                                if (!var7.isPassenger()) {
                                    var9++;
                                }
                            }

                            if (var9 > var2 - 1) {
                                this.hurtServer(var4, this.damageSources().cramming(), 6.0F);
                            }
                        }

                        super.numCollisions = Math.max(0, super.numCollisions - this.level().paperConfig().collisions.maxEntityCollisions);

                        for (Entity var10 : var3) {
                            if (super.numCollisions >= this.level().paperConfig().collisions.maxEntityCollisions) {
                                break;
                            }

                            var10.numCollisions++;
                            super.numCollisions++;
                            this.doPush(var10);
                        }
                    }
                }
            }
        }
    }

    public record Fallsounds(SoundEvent small, SoundEvent big) {
    }

    private static class ProcessableEffect {
        private Holder<MobEffect> type;
        private MobEffectInstance effect;
        private final org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause;

        private ProcessableEffect(MobEffectInstance effect, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
            this.effect = effect;
            this.cause = cause;
        }

        private ProcessableEffect(Holder<MobEffect> type, org.bukkit.event.entity.EntityPotionEffectEvent.Cause cause) {
            this.type = type;
            this.cause = cause;
        }
    }
}
