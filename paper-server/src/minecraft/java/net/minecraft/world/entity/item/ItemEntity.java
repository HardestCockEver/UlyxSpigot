package net.minecraft.world.entity.item;

import com.mojang.logging.LogUtils;
import io.papermc.paper.configuration.GlobalConfiguration;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.util.TriState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;
import org.ulyxspigot.ulyxspigot.debug.UlyxDebug;
import org.ulyxspigot.ulyxspigot.limiters.UlyxItemMergeLimiter;

public class ItemEntity extends Entity implements TraceableEntity {
    private static final EntityDataAccessor<ItemStack> DATA_ITEM = SynchedEntityData.defineId(ItemEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final float FLOAT_HEIGHT = 0.1F;
    public static final float EYE_HEIGHT = 0.2125F;
    private static final int LIFETIME = 6000;
    private static final int INFINITE_PICKUP_DELAY = 32767;
    private static final int INFINITE_LIFETIME = -32768;
    private static final int DEFAULT_HEALTH = 5;
    private static final short DEFAULT_AGE = 0;
    private static final short DEFAULT_PICKUP_DELAY = 0;
    public int age = 0;
    public int pickupDelay = 0;
    public int health = 5;
    public @Nullable EntityReference<Entity> thrower;
    public @Nullable UUID target;
    public final float bobOffs = this.random.nextFloat() * (float) Math.PI * 2.0F;
    public boolean canMobPickup = true;
    private int despawnRate = -1;
    public TriState frictionState = TriState.NOT_SET;

    public ItemEntity(EntityType<? extends ItemEntity> type, Level level) {
        super(type, level);
        if (GlobalConfiguration.get().misc.sendFullPosForItemEntities) {
            this.setRequiresPrecisePosition(true);
        }

        this.setYRot(super.random.nextFloat() * 360.0F);
    }

    public ItemEntity(Level level, double posX, double posY, double posZ, ItemStack stack) {
        this(EntityType.ITEM, level);
        this.setPos(posX, posY, posZ);
        this.setDeltaMovement(super.random.nextDouble() * 0.2 - 0.1, 0.2, super.random.nextDouble() * 0.2 - 0.1);
        this.setItem(stack);
    }

    public ItemEntity(Level level, double posX, double posY, double posZ, ItemStack stack, double deltaX, double deltaY, double deltaZ) {
        this(EntityType.ITEM, level);
        this.setPos(posX, posY, posZ);
        this.setDeltaMovement(deltaX, deltaY, deltaZ);
        this.setItem(stack);
    }

    @Override
    public boolean dampensVibrations() {
        return this.getItem().is(ItemTags.DAMPENS_VIBRATIONS);
    }

    public @Nullable Entity getOwner() {
        return EntityReference.getEntity(this.thrower, this.level());
    }

    @Override
    public void restoreFrom(Entity entity) {
        super.restoreFrom(entity);
        if (entity instanceof ItemEntity itemEntity) {
            this.thrower = itemEntity.thrower;
        }
    }

    @Override
    protected Entity.MovementEmission getMovementEmission() {
        return Entity.MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(Builder builder) {
        builder.define(DATA_ITEM, ItemStack.EMPTY);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void inactiveTick() {
        super.inactiveTick();
        if (this.pickupDelay > 0 && this.pickupDelay != 32767) {
            this.pickupDelay--;
        }

        if (this.age != -32768) {
            this.age++;
        }

        if (!this.level().isClientSide() && this.age >= this.despawnRate) {
            if (CraftEventFactory.callItemDespawnEvent(this).isCancelled()) {
                this.age = 0;
                return;
            }

            this.discard(Cause.DESPAWN);
        }
    }

    @Override
    public void tick() {
        if (this.getItem().isEmpty()) {
            this.discard(Cause.DESPAWN);
        } else {
            boolean firstTick = this.firstTick;
            super.tick();
            if (this.pickupDelay > 0 && this.pickupDelay != 32767) {
                this.pickupDelay--;
            }

            super.xo = this.getX();
            super.yo = this.getY();
            super.zo = this.getZ();
            Vec3 deltaMovement = this.getDeltaMovement();
            if (this.isInWater() && this.getFluidHeight(FluidTags.WATER) > 0.1F) {
                this.setUnderwaterMovement();
            } else if (this.isInLava() && this.getFluidHeight(FluidTags.LAVA) > 0.1F) {
                this.setUnderLavaMovement();
            } else {
                this.applyGravity();
            }

            if (this.level().isClientSide()) {
                super.noPhysics = false;
            } else {
                int interval = UlyxConfig.getTicksBetweenItemStuck();
                // Only defer checks for resting items. Never carry noPhysics past an escape without rechecking.
                boolean checkStuck = interval <= 1 || firstTick || super.noPhysics || !this.onGround()
                    || this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5F || (super.tickCount + this.getId()) % interval == 0;
                super.noPhysics = checkStuck && !this.level().noCollision(this, this.getBoundingBox().deflate(1.0E-7));
                if (super.noPhysics) {
                    this.moveTowardsClosestSpace(this.getX(), (this.getBoundingBox().minY + this.getBoundingBox().maxY) / 2.0, this.getZ());
                }
            }

            if (!this.onGround() || this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5F || (super.tickCount + this.getId()) % 4 == 0) {
                this.move(MoverType.SELF, this.getDeltaMovement());
                this.applyEffectsFromBlocks();
                float f = 0.98F;
                if (this.frictionState == TriState.FALSE) {
                    f = 1.0F;
                } else if (this.onGround()) {
                    f = this.level().getBlockState(this.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction() * 0.98F;
                }

                this.setDeltaMovement(this.getDeltaMovement().multiply(f, 0.98, f));
                if (this.onGround()) {
                    Vec3 deltaMovement1 = this.getDeltaMovement();
                    if (deltaMovement1.y < 0.0) {
                        this.setDeltaMovement(deltaMovement1.multiply(1.0, -0.5, 1.0));
                    }
                }
            }

            boolean flag = Mth.floor(super.xo) != Mth.floor(this.getX())
                || Mth.floor(super.yo) != Mth.floor(this.getY())
                || Mth.floor(super.zo) != Mth.floor(this.getZ());
            if (!this.level().isClientSide() && UlyxConfig.itemMergeSchedule().due(flag, super.tickCount, this.getId()) && this.isMergable()) {
                this.mergeWithNeighbours();
            }

            if (this.age != -32768) {
                this.age++;
            }

            super.needsSync = super.needsSync | this.updateInWaterStateAndDoFluidPushing();
            if (!this.level().isClientSide()) {
                double d = this.getDeltaMovement().subtract(deltaMovement).lengthSqr();
                if (d > 0.01) {
                    super.needsSync = true;
                }
            }

            if (!this.level().isClientSide() && this.age >= this.despawnRate) {
                if (CraftEventFactory.callItemDespawnEvent(this).isCancelled()) {
                    this.age = 0;
                    return;
                }

                this.discard(Cause.DESPAWN);
            }

            if (!this.level().isClientSide() && UlyxDebug.itemEntitiesEnabled()) {
                UlyxDebug.item(
                    this,
                    "tick",
                    this.age,
                    this.pickupDelay,
                    "despawnRate=" + this.despawnRate + " needsSync=" + super.needsSync + " noPhysics=" + super.noPhysics
                );
            }
        }
    }

    @Override
    public BlockPos getBlockPosBelowThatAffectsMyMovement() {
        return this.getOnPos(0.999999F);
    }

    private void setUnderwaterMovement() {
        this.setFluidMovement(0.99F);
    }

    private void setUnderLavaMovement() {
        this.setFluidMovement(0.95F);
    }

    private void setFluidMovement(double multiplier) {
        Vec3 deltaMovement = this.getDeltaMovement();
        this.setDeltaMovement(deltaMovement.x * multiplier, deltaMovement.y + (deltaMovement.y < 0.06F ? 5.0E-4F : 0.0F), deltaMovement.z * multiplier);
    }

    private void mergeWithNeighbours() {
        if (this.isMergable()) {
            double radius = this.level().spigotConfig.itemMerge;

            for (ItemEntity itemEntity : this.level()
                .getEntitiesOfClass(
                    ItemEntity.class,
                    this.getBoundingBox().inflate(radius, this.level().paperConfig().entities.behavior.onlyMergeItemsHorizontally ? 0.0 : radius - 0.5, radius),
                    neighbour -> neighbour != this && neighbour.isMergable()
                )) {
                if (itemEntity.isMergable()
                    && (
                        !this.level().paperConfig().fixes.fixItemsMergingThroughWalls
                            || this.level().clipDirect(this.position(), itemEntity.position(), CollisionContext.of(this)) != Type.BLOCK
                    )) {
                    if (!UlyxItemMergeLimiter.tryAcquireMerge(this.level())) {
                        break;
                    }

                    this.tryToMerge(itemEntity);
                    if (this.isRemoved()) {
                        break;
                    }
                }
            }
        }
    }

    private boolean isMergable() {
        ItemStack item = this.getItem();
        return this.isAlive() && this.pickupDelay != 32767 && this.age != -32768 && this.age < this.despawnRate && item.getCount() < item.getMaxStackSize();
    }

    private void tryToMerge(ItemEntity itemEntity) {
        ItemStack item = this.getItem();
        ItemStack item1 = itemEntity.getItem();
        if (Objects.equals(this.target, itemEntity.target) && areMergable(item, item1)) {
            if (item1.getCount() < item.getCount()) {
                merge(this, item, itemEntity, item1);
            } else {
                merge(itemEntity, item1, this, item);
            }
        }
    }

    public static boolean areMergable(ItemStack destinationStack, ItemStack originStack) {
        return originStack.getCount() + destinationStack.getCount() <= originStack.getMaxStackSize()
            && ItemStack.isSameItemSameComponents(destinationStack, originStack);
    }

    public static ItemStack merge(ItemStack destinationStack, ItemStack originStack, int amount) {
        int min = Math.min(Math.min(destinationStack.getMaxStackSize(), amount) - destinationStack.getCount(), originStack.getCount());
        ItemStack itemStack = destinationStack.copyWithCount(destinationStack.getCount() + min);
        originStack.shrink(min);
        return itemStack;
    }

    private static void merge(ItemEntity destinationEntity, ItemStack destinationStack, ItemStack originStack) {
        ItemStack itemStack = merge(destinationStack, originStack, 64);
        destinationEntity.setItem(itemStack);
    }

    private static void merge(ItemEntity destinationEntity, ItemStack destinationStack, ItemEntity originEntity, ItemStack originStack) {
        if (CraftEventFactory.callItemMergeEvent(originEntity, destinationEntity)) {
            merge(destinationEntity, destinationStack, originStack);
            destinationEntity.pickupDelay = Math.max(destinationEntity.pickupDelay, originEntity.pickupDelay);
            destinationEntity.age = Math.min(destinationEntity.age, originEntity.age);
            if (originStack.isEmpty()) {
                originEntity.discard(Cause.MERGE);
            }
        }
    }

    @Override
    public boolean fireImmune() {
        return !this.getItem().canBeHurtBy(this.damageSources().inFire()) || super.fireImmune();
    }

    @Override
    protected boolean shouldPlayLavaHurtSound() {
        return this.health <= 0 || super.tickCount % 10 == 0;
    }

    @Override
    public final boolean hurtClient(DamageSource damageSource) {
        return !this.isInvulnerableToBase(damageSource) && this.getItem().canBeHurtBy(damageSource);
    }

    @Override
    public final boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        if (this.isInvulnerableToBase(damageSource)) {
            return false;
        } else if (!(Boolean)level.getGameRules().get(GameRules.MOB_GRIEFING) && damageSource.getEntity() instanceof Mob) {
            return false;
        } else if (!this.getItem().canBeHurtBy(damageSource)) {
            return false;
        } else if (CraftEventFactory.handleNonLivingEntityDamageEvent(this, damageSource, amount)) {
            return false;
        } else {
            this.markHurt();
            this.health = (int)(this.health - amount);
            this.gameEvent(GameEvent.ENTITY_DAMAGE, damageSource.getEntity());
            if (this.health <= 0) {
                this.getItem().onDestroyed(this);
                this.discard(Cause.DEATH);
            }

            return true;
        }
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return !explosion.shouldAffectBlocklikeEntities() || super.ignoreExplosion(explosion);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putShort("Health", (short)this.health);
        output.putShort("Age", (short)this.age);
        output.putShort("PickupDelay", (short)this.pickupDelay);
        EntityReference.store(this.thrower, output, "Thrower");
        output.storeNullable("Owner", UUIDUtil.CODEC, this.target);
        if (!this.getItem().isEmpty()) {
            output.store("Item", ItemStack.CODEC, this.getItem());
        }

        if (this.frictionState != TriState.NOT_SET) {
            output.putString("Paper.FrictionState", this.frictionState.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.health = input.getShortOr("Health", (short)5);
        this.age = input.getShortOr("Age", (short)0);
        this.pickupDelay = input.getShortOr("PickupDelay", (short)0);
        this.target = (UUID)input.read("Owner", UUIDUtil.CODEC).orElse(null);
        this.thrower = EntityReference.read(input, "Thrower");
        this.setItem(input.read("Item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        input.getString("Paper.FrictionState").ifPresent(frictionState -> {
            try {
                this.frictionState = TriState.valueOf(frictionState);
            } catch (Exception var3) {
                LogUtils.getLogger().error("Unknown friction state {} for {}", frictionState, this);
            }
        });
        if (this.getItem().isEmpty()) {
            this.discard(null);
        }
    }

    @Override
    public void playerTouch(Player entity) {
        if (!this.level().isClientSide()) {
            ItemStack item = this.getItem();
            Item item1 = item.getItem();
            int count = item.getCount();
            int canHold = entity.getInventory().canHold(item);
            if (UlyxDebug.itemEntitiesEnabled()) {
                UlyxDebug.item(
                    this,
                    "pickup-attempt",
                    this.age,
                    this.pickupDelay,
                    "player=" + entity.getScoreboardName() + " canHold=" + canHold + " stackCount=" + count + " target=" + this.target
                );
            }

            if (UlyxConfig.isPerformanceOptimisePlayerPickup() && this.pickupDelay == 0 && canHold <= 0) {
                this.pickupDelay = 2;
                if (UlyxDebug.itemEntitiesEnabled()) {
                    UlyxDebug.item(this, "pickup-delayed-full-inventory", this.age, this.pickupDelay, "player=" + entity.getScoreboardName());
                }

                return;
            }

            int remaining = count - canHold;
            boolean flyAtPlayer = false;
            if (this.pickupDelay <= 0) {
                PlayerAttemptPickupItemEvent attemptEvent = new PlayerAttemptPickupItemEvent(
                    (org.bukkit.entity.Player)entity.getBukkitEntity(), (org.bukkit.entity.Item)this.getBukkitEntity(), remaining
                );
                this.level().getCraftServer().getPluginManager().callEvent(attemptEvent);
                flyAtPlayer = attemptEvent.getFlyAtPlayer();
                if (attemptEvent.isCancelled()) {
                    if (flyAtPlayer) {
                        entity.take(this, count);
                    }

                    if (UlyxDebug.itemEntitiesEnabled()) {
                        UlyxDebug.item(
                            this,
                            "pickup-cancelled-attempt-event",
                            this.age,
                            this.pickupDelay,
                            "player=" + entity.getScoreboardName() + " flyAtPlayer=" + flyAtPlayer
                        );
                    }

                    return;
                }
            }

            if (this.pickupDelay <= 0 && canHold > 0) {
                item.setCount(canHold);
                PlayerPickupItemEvent playerEvent = new PlayerPickupItemEvent(
                    (org.bukkit.entity.Player)entity.getBukkitEntity(), (org.bukkit.entity.Item)this.getBukkitEntity(), remaining
                );
                playerEvent.setCancelled(!playerEvent.getPlayer().getCanPickupItems());
                this.level().getCraftServer().getPluginManager().callEvent(playerEvent);
                flyAtPlayer = playerEvent.getFlyAtPlayer();
                if (playerEvent.isCancelled()) {
                    item.setCount(count);
                    if (flyAtPlayer) {
                        entity.take(this, count);
                    }

                    if (UlyxDebug.itemEntitiesEnabled()) {
                        UlyxDebug.item(
                            this,
                            "pickup-cancelled-player-event",
                            this.age,
                            this.pickupDelay,
                            "player=" + entity.getScoreboardName() + " flyAtPlayer=" + flyAtPlayer
                        );
                    }

                    return;
                }

                EntityPickupItemEvent entityEvent = new EntityPickupItemEvent(
                    entity.getBukkitEntity(), (org.bukkit.entity.Item)this.getBukkitEntity(), remaining
                );
                entityEvent.setCancelled(!entityEvent.getEntity().getCanPickupItems());
                this.level().getCraftServer().getPluginManager().callEvent(entityEvent);
                if (entityEvent.isCancelled()) {
                    item.setCount(count);
                    if (UlyxDebug.itemEntitiesEnabled()) {
                        UlyxDebug.item(this, "pickup-cancelled-entity-event", this.age, this.pickupDelay, "player=" + entity.getScoreboardName());
                    }

                    return;
                }

                ItemStack current = this.getItem();
                if (!item.equals(current)) {
                    item = current;
                } else {
                    item.setCount(canHold + remaining);
                }

                this.pickupDelay = 0;
            } else if (this.pickupDelay == 0) {
                this.pickupDelay = -1;
                if (UlyxDebug.itemEntitiesEnabled()) {
                    UlyxDebug.item(this, "pickup-no-capacity", this.age, this.pickupDelay, "player=" + entity.getScoreboardName() + " canHold=" + canHold);
                }
            }

            if (this.pickupDelay == 0 && (this.target == null || this.target.equals(entity.getUUID())) && entity.getInventory().add(item)) {
                if (flyAtPlayer) {
                    entity.take(this, count);
                }

                if (item.isEmpty()) {
                    this.discard(Cause.PICKUP);
                    item.setCount(count);
                }

                if (UlyxDebug.itemEntitiesEnabled()) {
                    UlyxDebug.item(this, "pickup-success", this.age, this.pickupDelay, "player=" + entity.getScoreboardName() + " originalCount=" + count);
                }

                entity.awardStat(Stats.ITEM_PICKED_UP.get(item1), count);
                entity.onItemPickup(this);
            }
        }
    }

    @Override
    public Component getName() {
        Component customName = this.getCustomName();
        return customName != null ? customName : this.getItem().getItemName();
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public @Nullable Entity teleport(TeleportTransition teleportTransition) {
        Entity entity = super.teleport(teleportTransition);
        if (!this.level().isClientSide() && entity instanceof ItemEntity itemEntity) {
            itemEntity.mergeWithNeighbours();
        }

        return entity;
    }

    public ItemStack getItem() {
        return (ItemStack)this.getEntityData().get(DATA_ITEM);
    }

    public void setItem(ItemStack stack) {
        this.getEntityData().set(DATA_ITEM, stack);
        this.despawnRate = this.level().paperConfig().entities.spawning.altItemDespawnRate.enabled
            ? this.level().paperConfig().entities.spawning.altItemDespawnRate.items.getOrDefault(stack.getItem(), this.level().spigotConfig.itemDespawnRate)
            : this.level().spigotConfig.itemDespawnRate;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ITEM.equals(key)) {
            this.getItem().setEntityRepresentation(this);
        }
    }

    public void setTarget(@Nullable UUID target) {
        this.target = target;
    }

    public void setThrower(Entity thrower) {
        this.thrower = EntityReference.of(thrower);
    }

    public int getAge() {
        return this.age;
    }

    public void setDefaultPickUpDelay() {
        this.pickupDelay = 10;
    }

    public void setNoPickUpDelay() {
        this.pickupDelay = 0;
    }

    public void setNeverPickUp() {
        this.pickupDelay = 32767;
    }

    public void setPickUpDelay(int pickupDelay) {
        this.pickupDelay = pickupDelay;
    }

    public boolean hasPickUpDelay() {
        return this.pickupDelay > 0;
    }

    public void setUnlimitedLifetime() {
        this.age = -32768;
    }

    public void setExtendedLifetime() {
        this.age = -6000;
    }

    public void makeFakeItem() {
        this.setNeverPickUp();
        this.age = this.despawnRate - 1;
    }

    public static float getSpin(float age, float bobOffset) {
        return age / 20.0F + bobOffset;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.AMBIENT;
    }

    @Override
    public float getVisualRotationYInDegrees() {
        return 180.0F - getSpin(this.getAge() + 0.5F, this.bobOffs) / (float) (Math.PI * 2) * 360.0F;
    }

    @Override
    public @Nullable SlotAccess getSlot(int slot) {
        return slot == 0 ? SlotAccess.of(this::getItem, this::setItem) : super.getSlot(slot);
    }
}
