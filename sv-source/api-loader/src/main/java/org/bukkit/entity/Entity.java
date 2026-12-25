package org.bukkit.entity;

import io.papermc.paper.datacomponent.DataComponentView;
import io.papermc.paper.entity.LookAnchor;
import io.papermc.paper.entity.TeleportFlag;
import io.papermc.paper.math.Position;
import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.kyori.adventure.sound.Sound.Emitter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.event.HoverEventSource;
import net.kyori.adventure.text.event.HoverEvent.ShowEntity;
import net.kyori.adventure.util.TriState;
import org.bukkit.Chunk;
import org.bukkit.EntityEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Nameable;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.command.CommandSender;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.Metadatable;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Internal;

public interface Entity extends Metadatable, CommandSender, Nameable, PersistentDataHolder, HoverEventSource<ShowEntity>, Emitter, DataComponentView {
    @NotNull
    Location getLocation();

    @Contract("null -> null; !null -> !null")
    @Nullable
    Location getLocation(@Nullable Location var1);

    void setVelocity(@NotNull Vector var1);

    @NotNull
    Vector getVelocity();

    double getHeight();

    double getWidth();

    @NotNull
    BoundingBox getBoundingBox();

    boolean isOnGround();

    boolean isInWater();

    @NotNull
    World getWorld();

    void setRotation(float var1, float var2);

    default boolean teleport(@NotNull Location location, @NotNull TeleportFlag... teleportFlags) {
        return this.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN, teleportFlags);
    }

    boolean teleport(@NotNull Location var1, @NotNull PlayerTeleportEvent.TeleportCause var2, @NotNull TeleportFlag... var3);

    void lookAt(double var1, double var3, double var5, @NotNull LookAnchor var7);

    default void lookAt(@NotNull Position position, @NotNull LookAnchor entityAnchor) {
        this.lookAt(position.x(), position.y(), position.z(), entityAnchor);
    }

    boolean teleport(@NotNull Location var1);

    boolean teleport(@NotNull Location var1, @NotNull PlayerTeleportEvent.TeleportCause var2);

    boolean teleport(@NotNull Entity var1);

    boolean teleport(@NotNull Entity var1, @NotNull PlayerTeleportEvent.TeleportCause var2);

    default @NotNull CompletableFuture<Boolean> teleportAsync(@NotNull Location loc) {
        return this.teleportAsync(loc, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    default @NotNull CompletableFuture<Boolean> teleportAsync(@NotNull Location loc, @NotNull PlayerTeleportEvent.TeleportCause cause) {
        final class Holder {
            static final TeleportFlag[] EMPTY_FLAGS = new TeleportFlag[0];
        }

        return this.teleportAsync(loc, cause, Holder.EMPTY_FLAGS);
    }

    default @NotNull CompletableFuture<Boolean> teleportAsync(@NotNull Location loc, @NotNull TeleportFlag... teleportFlags) {
        return this.teleportAsync(loc, PlayerTeleportEvent.TeleportCause.PLUGIN, teleportFlags);
    }

    @NotNull CompletableFuture<Boolean> teleportAsync(@NotNull Location var1, @NotNull PlayerTeleportEvent.TeleportCause var2, @NotNull TeleportFlag... var3);

    @NotNull
    List<Entity> getNearbyEntities(double var1, double var3, double var5);

    int getEntityId();

    int getFireTicks();

    int getMaxFireTicks();

    void setFireTicks(int var1);

    @Deprecated
    void setVisualFire(boolean var1);

    void setVisualFire(@NotNull TriState var1);

    @Deprecated
    boolean isVisualFire();

    @NotNull
    TriState getVisualFire();

    int getFreezeTicks();

    int getMaxFreezeTicks();

    void setFreezeTicks(int var1);

    boolean isFrozen();

    void setInvisible(boolean var1);

    boolean isInvisible();

    void setNoPhysics(boolean var1);

    boolean hasNoPhysics();

    boolean isFreezeTickingLocked();

    void lockFreezeTicks(boolean var1);

    void remove();

    boolean isDead();

    boolean isValid();

    @NotNull
    @Override
    Server getServer();

    boolean isPersistent();

    void setPersistent(boolean var1);

    @Deprecated(since = "1.11.2")
    @Nullable
    Entity getPassenger();

    @Deprecated(since = "1.11.2")
    boolean setPassenger(@NotNull Entity var1);

    @NotNull
    List<Entity> getPassengers();

    boolean addPassenger(@NotNull Entity var1);

    boolean removePassenger(@NotNull Entity var1);

    boolean isEmpty();

    boolean eject();

    @NotNull
    ItemStack getPickItemStack();

    float getFallDistance();

    void setFallDistance(float var1);

    @Deprecated(since = "1.20.4", forRemoval = true)
    @Internal
    void setLastDamageCause(@Nullable EntityDamageEvent var1);

    @Nullable
    EntityDamageEvent getLastDamageCause();

    @NotNull
    UUID getUniqueId();

    int getTicksLived();

    void setTicksLived(int var1);

    void playEffect(@NotNull EntityEffect var1);

    @NotNull
    EntityType getType();

    @NotNull
    Sound getSwimSound();

    @NotNull
    Sound getSwimSplashSound();

    @NotNull
    Sound getSwimHighSpeedSplashSound();

    boolean isInsideVehicle();

    boolean leaveVehicle();

    @Nullable
    Entity getVehicle();

    void setCustomNameVisible(boolean var1);

    boolean isCustomNameVisible();

    void setVisibleByDefault(boolean var1);

    boolean isVisibleByDefault();

    @NotNull
    Set<Player> getTrackedBy();

    boolean isTrackedBy(@NotNull Player var1);

    void setGlowing(boolean var1);

    boolean isGlowing();

    void setInvulnerable(boolean var1);

    boolean isInvulnerable();

    boolean isSilent();

    void setSilent(boolean var1);

    boolean hasGravity();

    void setGravity(boolean var1);

    int getPortalCooldown();

    void setPortalCooldown(int var1);

    @NotNull
    Set<String> getScoreboardTags();

    boolean addScoreboardTag(@NotNull String var1);

    boolean removeScoreboardTag(@NotNull String var1);

    @NotNull
    PistonMoveReaction getPistonMoveReaction();

    @NotNull
    BlockFace getFacing();

    @NotNull
    Pose getPose();

    boolean isSneaking();

    void setSneaking(boolean var1);

    default void setPose(@NotNull Pose pose) {
        this.setPose(pose, false);
    }

    void setPose(@NotNull Pose var1, boolean var2);

    boolean hasFixedPose();

    @NotNull
    SpawnCategory getSpawnCategory();

    boolean isInWorld();

    @Nullable
    @Experimental
    String getAsString();

    @Nullable
    @Experimental
    EntitySnapshot createSnapshot();

    @NotNull
    @Experimental
    Entity copy();

    @NotNull
    @Experimental
    Entity copy(@NotNull Location var1);

    @NotNull
    Entity.Spigot spigot();

    @NotNull Component teamDisplayName();

    @NotNull
    default HoverEvent<ShowEntity> asHoverEvent(@NotNull UnaryOperator<ShowEntity> op) {
        return HoverEvent.showEntity(op.apply(ShowEntity.of(this.getType().getKey(), this.getUniqueId(), this.customName())));
    }

    @Nullable
    Location getOrigin();

    boolean fromMobSpawner();

    @NotNull
    default Chunk getChunk() {
        return this.getLocation().getChunk();
    }

    @NotNull
    CreatureSpawnEvent.SpawnReason getEntitySpawnReason();

    boolean isUnderWater();

    boolean isInRain();

    @Deprecated(since = "1.21.5")
    default boolean isInBubbleColumn() {
        return this.getWorld().getBlockAt(this.getLocation()).getType() == Material.BUBBLE_COLUMN;
    }

    @Deprecated(since = "1.21.5")
    default boolean isInWaterOrRain() {
        return this.isInWater() || this.isInRain();
    }

    @Deprecated(since = "1.21.5")
    default boolean isInWaterOrBubbleColumn() {
        return this.isInWater();
    }

    @Deprecated(since = "1.21.5")
    default boolean isInWaterOrRainOrBubbleColumn() {
        return this.isInWaterOrRain();
    }

    boolean isInLava();

    boolean isTicking();

    @Deprecated
    @NotNull
    Set<Player> getTrackedPlayers();

    default boolean spawnAt(@NotNull Location location) {
        return this.spawnAt(location, CreatureSpawnEvent.SpawnReason.DEFAULT);
    }

    boolean spawnAt(@NotNull Location var1, @NotNull CreatureSpawnEvent.SpawnReason var2);

    boolean isInPowderedSnow();

    double getX();

    double getY();

    double getZ();

    float getPitch();

    float getYaw();

    boolean collidesAt(@NotNull Location var1);

    boolean wouldCollideUsing(@NotNull BoundingBox var1);

    @NotNull
    EntityScheduler getScheduler();

    @NotNull
    String getScoreboardEntryName();

    void broadcastHurtAnimation(@NotNull Collection<Player> var1);

    public static class Spigot extends CommandSender.Spigot {
    }
}
