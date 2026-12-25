package net.minecraft.world.entity.projectile;

import com.google.common.base.MoreObjects;
import gg.pufferfish.pufferfish.PufferfishConfig;
import it.unimi.dsi.fastutil.doubles.DoubleDoubleImmutablePair;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.AbstractWindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityRemoveEvent.Cause;
import org.bukkit.projectiles.ProjectileSource;
import org.jspecify.annotations.Nullable;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public abstract class Projectile extends Entity implements TraceableEntity {
    private static final boolean DEFAULT_LEFT_OWNER = false;
    private static final boolean DEFAULT_HAS_BEEN_SHOT = false;
    public @Nullable EntityReference<Entity> owner;
    public boolean leftOwner = false;
    private boolean leftOwnerChecked;
    public boolean hasBeenShot = false;
    private @Nullable Entity lastDeflectedBy;
    protected boolean hitCancelled = false;
    private static int loadedThisTick = 0;
    private static int loadedTick;
    private int loadedLifetime = 0;

    protected Projectile(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    @Override
    public void setPos(double x, double y, double z) {
        int newX = Mth.floor(x) >> 4;
        int newZ = Mth.floor(z) >> 4;
        if (this.valid && this.level() instanceof ServerLevel level
            && (this.chunkPosition().x != newX || this.chunkPosition().z != newZ) && !level.hasChunk(newX, newZ)) {
            if (this.loadedLifetime >= PufferfishConfig.getMaxProjectileLoadsPerProjectile()) {
                this.discard();
                return;
            }

            int currentTick = MinecraftServer.currentTick;
            if (loadedTick != currentTick) {
                loadedTick = currentTick;
                loadedThisTick = 0;
            }
            if (loadedThisTick >= PufferfishConfig.getMaxProjectileLoadsPerTick()) {
                return;
            }

            // A deferred move consumes neither budget.
            loadedThisTick++;
            this.loadedLifetime++;
        }

        super.setPos(x, y, z);
    }

    protected void setOwner(@Nullable EntityReference<Entity> owner) {
        this.owner = owner;
        this.refreshProjectileSource(false);
    }

    public void setOwner(@Nullable Entity owner) {
        this.setOwner(EntityReference.of(owner));
    }

    public void refreshProjectileSource(boolean fillCache) {
        if (fillCache) {
            this.getOwner();
        }

        Entity owner = this.getOwner();
        if (owner != null && super.projectileSource == null && owner.getBukkitEntity() instanceof ProjectileSource projSource) {
            super.projectileSource = projSource;
        }
    }

    public @Nullable Entity getOwner() {
        return EntityReference.getEntity(this.owner, this.level());
    }

    public Entity getEffectSource() {
        return (Entity)MoreObjects.firstNonNull(this.getOwner(), this);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        EntityReference.store(this.owner, output, "Owner");
        if (this.loadedLifetime > 0) {
            output.putInt("Ulyx.ProjectileChunkLoads", this.loadedLifetime);
        }
        if (this.leftOwner) {
            output.putBoolean("LeftOwner", true);
        }

        output.putBoolean("HasBeenShot", this.hasBeenShot);
    }

    protected boolean ownedBy(Entity entity) {
        return this.owner != null && this.owner.matches(entity);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.setOwner(EntityReference.read(input, "Owner"));
        this.loadedLifetime = Math.max(0, input.getIntOr("Ulyx.ProjectileChunkLoads", 0));
        if (this instanceof ThrownEnderpearl
            && this.level().paperConfig().fixes.disableUnloadedChunkEnderpearlExploit
            && this.level().paperConfig().misc.legacyEnderPearlBehavior) {
            this.owner = null;
        }

        this.leftOwner = input.getBooleanOr("LeftOwner", false);
        this.hasBeenShot = input.getBooleanOr("HasBeenShot", false);
    }

    @Override
    public void restoreFrom(Entity entity) {
        super.restoreFrom(entity);
        if (entity instanceof Projectile projectile) {
            this.owner = projectile.owner;
        }
    }

    @Override
    public void tick() {
        if (!this.hasBeenShot) {
            this.gameEvent(GameEvent.PROJECTILE_SHOOT, this.getOwner());
            this.hasBeenShot = true;
        }

        this.checkLeftOwner();
        super.tick();
        this.leftOwnerChecked = false;
    }

    protected void checkLeftOwner() {
        if (!this.leftOwner && !this.leftOwnerChecked) {
            this.leftOwner = this.isOutsideOwnerCollisionRange();
            this.leftOwnerChecked = true;
        }
    }

    private boolean isOutsideOwnerCollisionRange() {
        Entity owner = this.getOwner();
        if (owner != null) {
            AABB aabb = this.getBoundingBox().expandTowards(this.getDeltaMovement()).inflate(1.0);
            return owner.getRootVehicle()
                .getSelfAndPassengers()
                .filter(EntitySelector.CAN_BE_PICKED)
                .noneMatch(entity -> aabb.intersects(entity.getBoundingBox()));
        } else {
            return true;
        }
    }

    public Vec3 getMovementToShoot(double x, double y, double z, float velocity, float inaccuracy) {
        return new Vec3(x, y, z)
            .normalize()
            .add(
                super.random.triangle(0.0, 0.0172275 * inaccuracy),
                super.random.triangle(0.0, 0.0172275 * inaccuracy),
                super.random.triangle(0.0, 0.0172275 * inaccuracy)
            )
            .scale(velocity);
    }

    public void shoot(double x, double y, double z, float velocity, float inaccuracy) {
        Vec3 movementToShoot = this.getMovementToShoot(x, y, z, velocity, inaccuracy);
        this.setDeltaMovement(movementToShoot);
        super.needsSync = true;
        double d = movementToShoot.horizontalDistance();
        this.setYRot((float)(Mth.atan2(movementToShoot.x, movementToShoot.z) * 180.0 / (float) Math.PI));
        this.setXRot((float)(Mth.atan2(movementToShoot.y, d) * 180.0 / (float) Math.PI));
        super.yRotO = this.getYRot();
        super.xRotO = this.getXRot();
    }

    public void shootFromRotation(Entity shooter, float x, float y, float z, float velocity, float inaccuracy) {
        float f = -Mth.sin(y * (float) (Math.PI / 180.0)) * Mth.cos(x * (float) (Math.PI / 180.0));
        float f1 = -Mth.sin((x + z) * (float) (Math.PI / 180.0));
        float f2 = Mth.cos(y * (float) (Math.PI / 180.0)) * Mth.cos(x * (float) (Math.PI / 180.0));
        this.shoot(f, f1, f2, velocity, inaccuracy);
        Vec3 knownMovement = shooter.getKnownMovement();
        if (Double.isNaN(knownMovement.x) || Double.isNaN(knownMovement.y) || Double.isNaN(knownMovement.z)) {
            knownMovement = new Vec3(0.0, 0.0, 0.0);
        }

        if (!shooter.level().paperConfig().misc.disableRelativeProjectileVelocity) {
            this.setDeltaMovement(this.getDeltaMovement().add(knownMovement.x, shooter.onGround() ? 0.0 : knownMovement.y, knownMovement.z));
        }
    }

    @Override
    public void onAboveBubbleColumn(boolean downwards, BlockPos pos) {
        double d = downwards ? -0.03 : 0.1;
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, d, 0.0));
        sendBubbleColumnParticles(this.level(), pos);
    }

    @Override
    public void onInsideBubbleColumn(boolean downwards) {
        double d = downwards ? -0.03 : 0.06;
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, d, 0.0));
        this.resetFallDistance();
    }

    public static <T extends Projectile> T spawnProjectileFromRotation(
        Projectile.ProjectileFactory<T> factory, ServerLevel level, ItemStack spawnedFrom, LivingEntity owner, float z, float velocity, float inaccuracy
    ) {
        return spawnProjectileFromRotationDelayed(factory, level, spawnedFrom, owner, z, velocity, inaccuracy).spawn();
    }

    public static <T extends Projectile> Projectile.Delayed<T> spawnProjectileFromRotationDelayed(
        Projectile.ProjectileFactory<T> factory, ServerLevel level, ItemStack spawnedFrom, LivingEntity owner, float z, float velocity, float inaccuracy
    ) {
        return spawnProjectileDelayed(
            factory.create(level, owner, spawnedFrom),
            level,
            spawnedFrom,
            projectile -> projectile.shootFromRotation(owner, owner.getXRot(), owner.getYRot(), z, velocity, inaccuracy)
        );
    }

    public static <T extends Projectile> T spawnProjectileUsingShoot(
        Projectile.ProjectileFactory<T> factory,
        ServerLevel level,
        ItemStack spawnedFrom,
        LivingEntity owner,
        double x,
        double y,
        double z,
        float velocity,
        float inaccuracy
    ) {
        return spawnProjectile(factory.create(level, owner, spawnedFrom), level, spawnedFrom, projectile -> projectile.shoot(x, y, z, velocity, inaccuracy));
    }

    public static <T extends Projectile> T spawnProjectileUsingShoot(
        T projectile, ServerLevel level, ItemStack spawnedFrom, double x, double y, double z, float velocity, float inaccuracy
    ) {
        return spawnProjectileUsingShootDelayed(projectile, level, spawnedFrom, x, y, z, velocity, inaccuracy).spawn();
    }

    public static <T extends Projectile> Projectile.Delayed<T> spawnProjectileUsingShootDelayed(
        T projectile, ServerLevel level, ItemStack spawnedFrom, double x, double y, double z, float velocity, float inaccuracy
    ) {
        return spawnProjectileDelayed(projectile, level, spawnedFrom, projectile1 -> projectile.shoot(x, y, z, velocity, inaccuracy));
    }

    public static <T extends Projectile> T spawnProjectile(T projectile, ServerLevel level, ItemStack spawnedFrom) {
        return spawnProjectile(projectile, level, spawnedFrom, projectile1 -> {});
    }

    public static <T extends Projectile> T spawnProjectile(T projectile, ServerLevel level, ItemStack stack, Consumer<T> adapter) {
        return spawnProjectileDelayed(projectile, level, stack, adapter).spawn();
    }

    public static <T extends Projectile> Projectile.Delayed<T> spawnProjectileDelayed(T projectile, ServerLevel level, ItemStack stack, Consumer<T> adapter) {
        adapter.accept(projectile);
        return new Projectile.Delayed<>(projectile, level, stack);
    }

    public void applyOnProjectileSpawned(ServerLevel level, ItemStack spawnedFrom) {
        EnchantmentHelper.onProjectileSpawned(level, spawnedFrom, this, item -> {});
        if (this instanceof AbstractArrow abstractArrow) {
            ItemStack weaponItem = abstractArrow.getWeaponItem();
            if (weaponItem != null && !weaponItem.isEmpty() && !spawnedFrom.getItem().equals(weaponItem.getItem())) {
                EnchantmentHelper.onProjectileSpawned(level, weaponItem, this, abstractArrow::onItemBreak);
            }
        }
    }

    public ProjectileDeflection preHitTargetOrDeflectSelf(HitResult hitResult) {
        ProjectileHitEvent event = CraftEventFactory.callProjectileHitEvent(this, hitResult);
        this.hitCancelled = event != null && event.isCancelled();
        if (hitResult.getType() != Type.BLOCK && this.hitCancelled) {
            if (this instanceof AbstractWindCharge) {
                this.discard(Cause.HIT);
            }

            return ProjectileDeflection.NONE;
        } else {
            return this.hitTargetOrDeflectSelf(hitResult);
        }
    }

    protected ProjectileDeflection hitTargetOrDeflectSelf(HitResult hitResult) {
        if (hitResult.getType() == Type.ENTITY) {
            EntityHitResult entityHitResult = (EntityHitResult)hitResult;
            Entity entity = entityHitResult.getEntity();
            ProjectileDeflection projectileDeflection = entity.deflection(this);
            if (projectileDeflection != ProjectileDeflection.NONE) {
                if (entity != this.lastDeflectedBy && this.deflect(projectileDeflection, entity, this.owner, false)) {
                    this.lastDeflectedBy = entity;
                }

                return projectileDeflection;
            }
        } else if (this.shouldBounceOnWorldBorder() && hitResult instanceof BlockHitResult blockHitResult && blockHitResult.isWorldBorderHit()) {
            ProjectileDeflection projectileDeflection1 = ProjectileDeflection.REVERSE;
            if (this.deflect(projectileDeflection1, null, this.owner, false)) {
                this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
                return projectileDeflection1;
            }
        }

        this.onHit(hitResult);
        return ProjectileDeflection.NONE;
    }

    protected boolean shouldBounceOnWorldBorder() {
        return false;
    }

    public boolean deflect(ProjectileDeflection deflection, @Nullable Entity entity, @Nullable EntityReference<Entity> owner, boolean deflectedByPlayer) {
        deflection.deflect(this, entity, super.random);
        if (!this.level().isClientSide()) {
            this.setOwner(owner);
            this.onDeflection(deflectedByPlayer);
        }

        return true;
    }

    protected void onDeflection(boolean deflectedByPlayer) {
    }

    protected void onItemBreak(Item item) {
    }

    protected void onHit(HitResult result) {
        Type type = result.getType();
        if (type == Type.ENTITY) {
            EntityHitResult entityHitResult = (EntityHitResult)result;
            Entity entity = entityHitResult.getEntity();
            if (entity.getType().is(EntityTypeTags.REDIRECTABLE_PROJECTILE) && entity instanceof Projectile projectile) {
                projectile.deflect(ProjectileDeflection.AIM_DEFLECT, this.getOwner(), this.owner, true);
            }

            this.onHitEntity(entityHitResult);
            this.level().gameEvent(GameEvent.PROJECTILE_LAND, result.getLocation(), Context.of(this, null));
        } else if (type == Type.BLOCK) {
            BlockHitResult blockHitResult = (BlockHitResult)result;
            this.onHitBlock(blockHitResult);
            BlockPos blockPos = blockHitResult.getBlockPos();
            this.level().gameEvent(GameEvent.PROJECTILE_LAND, blockPos, Context.of(this, this.level().getBlockState(blockPos)));
        }
    }

    protected void onHitEntity(EntityHitResult result) {
    }

    protected void onHitBlock(BlockHitResult result) {
        if (!this.hitCancelled) {
            BlockState blockState = this.level().getBlockState(result.getBlockPos());
            blockState.onProjectileHit(this.level(), blockState, result, this);
        }
    }

    public boolean canHitEntityPublic(Entity target) {
        return this.canHitEntity(target);
    }

    protected boolean canHitEntity(Entity target) {
        if (!target.canBeHitByProjectile()) {
            return false;
        } else {
            Entity owner = this.getOwner();
            if (owner instanceof ServerPlayer) {
                org.bukkit.entity.Entity collided = target.getBukkitEntity();
                Player shooter = (Player)owner.getBukkitEntity();
                if (!shooter.canSee(collided)) {
                    return false;
                }
            }

            if (UlyxConfig.isCombatEnableBowBoosting()
                && (this.getType() == EntityType.ARROW || this.getType() == EntityType.SPECTRAL_ARROW)
                && owner == target) {
                return true;
            } else {
                return UlyxConfig.isCombatOldCollisionsProjectile()
                    ? owner == null || !owner.isPassengerOfSameVehicle(target)
                    : owner == null || this.leftOwner || !owner.isPassengerOfSameVehicle(target);
            }
        }
    }

    protected void updateRotation() {
        Vec3 deltaMovement = this.getDeltaMovement();
        double d = deltaMovement.horizontalDistance();
        this.setXRot(lerpRotation(super.xRotO, (float)(Mth.atan2(deltaMovement.y, d) * 180.0 / (float) Math.PI)));
        this.setYRot(lerpRotation(super.yRotO, (float)(Mth.atan2(deltaMovement.x, deltaMovement.z) * 180.0 / (float) Math.PI)));
    }

    protected static float lerpRotation(float currentRotation, float targetRotation) {
        currentRotation += Math.round((targetRotation - currentRotation) / 360.0F) * 360.0F;
        return Mth.lerp(0.2F, currentRotation, targetRotation);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        Entity owner = this.getOwner();
        return new ClientboundAddEntityPacket(this, entity, owner == null ? 0 : owner.getId());
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        Entity entity = this.level().getEntity(packet.getData());
        if (entity != null) {
            this.setOwner(entity);
        }
    }

    @Override
    public boolean mayInteract(ServerLevel level, BlockPos pos) {
        Entity owner = this.getOwner();
        return owner instanceof net.minecraft.world.entity.player.Player
            ? owner.mayInteract(level, pos)
            : owner == null || (Boolean)level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    public boolean mayBreak(ServerLevel level) {
        return this.getType().is(EntityTypeTags.IMPACT_PROJECTILES) && (Boolean)level.getGameRules().get(GameRules.PROJECTILES_CAN_BREAK_BLOCKS);
    }

    @Override
    public boolean isPickable() {
        return this.getType().is(EntityTypeTags.REDIRECTABLE_PROJECTILE);
    }

    @Override
    public float getPickRadius() {
        return this.isPickable() ? 1.0F : 0.0F;
    }

    public DoubleDoubleImmutablePair calculateHorizontalHurtKnockbackDirection(LivingEntity entity, DamageSource damageSource) {
        double d = this.getDeltaMovement().x;
        double d1 = this.getDeltaMovement().z;
        return DoubleDoubleImmutablePair.of(d, d1);
    }

    @Override
    public int getDimensionChangingDelay() {
        return 2;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource damageSource, float amount) {
        if (!this.isInvulnerableToBase(damageSource)) {
            this.markHurt();
        }

        return false;
    }

    public record Delayed<T extends Projectile>(T projectile, ServerLevel world, ItemStack projectileStack) {
        public boolean attemptSpawn() {
            if (!this.world.addFreshEntity(this.projectile)) {
                return false;
            } else {
                this.projectile.applyOnProjectileSpawned(this.world, this.projectileStack);
                return true;
            }
        }

        public T spawn() {
            this.attemptSpawn();
            return this.projectile();
        }

        public boolean attemptSpawn(SpawnReason reason) {
            if (!this.world.addFreshEntity(this.projectile, reason)) {
                return false;
            } else {
                this.projectile.applyOnProjectileSpawned(this.world, this.projectileStack);
                return true;
            }
        }

        public T spawn(SpawnReason reason) {
            this.attemptSpawn(reason);
            return this.projectile();
        }
    }

    @FunctionalInterface
    public interface ProjectileFactory<T extends Projectile> {
        T create(ServerLevel var1, LivingEntity var2, ItemStack var3);
    }
}
