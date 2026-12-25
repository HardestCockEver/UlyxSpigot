package org.bukkit.entity;

import com.destroystokyo.paper.block.TargetBlockInfo;
import com.destroystokyo.paper.entity.TargetEntityInfo;
import com.google.common.base.Preconditions;
import io.papermc.paper.entity.Frictional;
import io.papermc.paper.world.damagesource.CombatTracker;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attributable;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.memory.MemoryKey;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.RayTraceResult;
import org.checkerframework.checker.index.qual.NonNegative;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.Obsolete;

public interface LivingEntity extends Attributable, Damageable, ProjectileSource, Frictional {
    double getEyeHeight();

    double getEyeHeight(boolean var1);

    @NotNull
    Location getEyeLocation();

    @NotNull
    List<Block> getLineOfSight(@Nullable Set<Material> var1, int var2);

    @NotNull
    Block getTargetBlock(@Nullable Set<Material> var1, int var2);

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    default Block getTargetBlock(int maxDistance) {
        return this.getTargetBlock(maxDistance, TargetBlockInfo.FluidMode.NEVER);
    }

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    Block getTargetBlock(int var1, @NotNull TargetBlockInfo.FluidMode var2);

    @Nullable
    default BlockFace getTargetBlockFace(int maxDistance) {
        return this.getTargetBlockFace(maxDistance, FluidCollisionMode.NEVER);
    }

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    BlockFace getTargetBlockFace(int var1, @NotNull TargetBlockInfo.FluidMode var2);

    @Nullable
    BlockFace getTargetBlockFace(int var1, @NotNull FluidCollisionMode var2);

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    default TargetBlockInfo getTargetBlockInfo(int maxDistance) {
        return this.getTargetBlockInfo(maxDistance, TargetBlockInfo.FluidMode.NEVER);
    }

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    TargetBlockInfo getTargetBlockInfo(int var1, @NotNull TargetBlockInfo.FluidMode var2);

    @Nullable
    default Entity getTargetEntity(int maxDistance) {
        return this.getTargetEntity(maxDistance, false);
    }

    @Nullable
    Entity getTargetEntity(int var1, boolean var2);

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    default TargetEntityInfo getTargetEntityInfo(int maxDistance) {
        return this.getTargetEntityInfo(maxDistance, false);
    }

    @Nullable
    default RayTraceResult rayTraceEntities(int maxDistance) {
        return this.rayTraceEntities(maxDistance, false);
    }

    @Deprecated(forRemoval = true, since = "1.19.3")
    @Nullable
    TargetEntityInfo getTargetEntityInfo(int var1, boolean var2);

    @Nullable
    RayTraceResult rayTraceEntities(int var1, boolean var2);

    @NotNull
    List<Block> getLastTwoTargetBlocks(@Nullable Set<Material> var1, int var2);

    @Nullable
    default Block getTargetBlockExact(int maxDistance) {
        return this.getTargetBlockExact(maxDistance, FluidCollisionMode.NEVER);
    }

    @Nullable
    Block getTargetBlockExact(int var1, @NotNull FluidCollisionMode var2);

    @Nullable
    default RayTraceResult rayTraceBlocks(double maxDistance) {
        return this.rayTraceBlocks(maxDistance, FluidCollisionMode.NEVER);
    }

    @Nullable
    RayTraceResult rayTraceBlocks(double var1, @NotNull FluidCollisionMode var3);

    int getRemainingAir();

    void setRemainingAir(int var1);

    int getMaximumAir();

    void setMaximumAir(int var1);

    @Deprecated(forRemoval = true, since = "1.20.4")
    @Nullable
    ItemStack getItemInUse();

    @Deprecated(forRemoval = true, since = "1.20.4")
    int getItemInUseTicks();

    @Deprecated(forRemoval = true, since = "1.20.4")
    void setItemInUseTicks(int var1);

    @NonNegative int getArrowCooldown();

    void setArrowCooldown(@NonNegative int var1);

    @NonNegative int getArrowsInBody();

    default void setArrowsInBody(@NonNegative int count) {
        this.setArrowsInBody(count, false);
    }

    void setArrowsInBody(@NonNegative int var1, boolean var2);

    @Deprecated(since = "1.21.10")
    default void setNextArrowRemoval(@NonNegative int ticks) {
        this.setArrowCooldown(ticks);
    }

    @Deprecated(since = "1.21.10")
    default @NonNegative int getNextArrowRemoval() {
        return this.getArrowCooldown();
    }

    @NonNegative int getBeeStingerCooldown();

    void setBeeStingerCooldown(@NonNegative int var1);

    @NonNegative int getBeeStingersInBody();

    void setBeeStingersInBody(@NonNegative int var1);

    @Deprecated(since = "1.21.10")
    default void setNextBeeStingerRemoval(@NonNegative int ticks) {
        this.setBeeStingerCooldown(ticks);
    }

    @Deprecated(since = "1.21.10")
    default @NonNegative int getNextBeeStingerRemoval() {
        return this.getBeeStingerCooldown();
    }

    int getMaximumNoDamageTicks();

    void setMaximumNoDamageTicks(int var1);

    double getLastDamage();

    void setLastDamage(double var1);

    int getNoDamageTicks();

    void setNoDamageTicks(int var1);

    int getNoActionTicks();

    void setNoActionTicks(int var1);

    @Nullable
    Player getKiller();

    void setKiller(@Nullable Player var1);

    default boolean addPotionEffect(@NotNull PotionEffect effect) {
        return this.addPotionEffect(effect, false);
    }

    @Deprecated(since = "1.15.2")
    boolean addPotionEffect(@NotNull PotionEffect var1, boolean var2);

    boolean addPotionEffects(@NotNull Collection<PotionEffect> var1);

    boolean hasPotionEffect(@NotNull PotionEffectType var1);

    @Nullable
    PotionEffect getPotionEffect(@NotNull PotionEffectType var1);

    void removePotionEffect(@NotNull PotionEffectType var1);

    @NotNull
    Collection<PotionEffect> getActivePotionEffects();

    boolean clearActivePotionEffects();

    boolean hasLineOfSight(@NotNull Entity var1);

    boolean hasLineOfSight(@NotNull Location var1);

    boolean getRemoveWhenFarAway();

    void setRemoveWhenFarAway(boolean var1);

    @Nullable
    EntityEquipment getEquipment();

    void setCanPickupItems(boolean var1);

    boolean getCanPickupItems();

    boolean isLeashed();

    @NotNull
    Entity getLeashHolder() throws IllegalStateException;

    boolean setLeashHolder(@Nullable Entity var1);

    boolean isGliding();

    void setGliding(boolean var1);

    boolean isSwimming();

    @Deprecated
    void setSwimming(boolean var1);

    boolean isRiptiding();

    void setRiptiding(boolean var1);

    boolean isSleeping();

    boolean isClimbing();

    void setAI(boolean var1);

    boolean hasAI();

    void attack(@NotNull Entity var1);

    void swingMainHand();

    void swingOffHand();

    void playHurtAnimation(float var1);

    void setCollidable(boolean var1);

    boolean isCollidable();

    @NotNull
    Set<UUID> getCollidableExemptions();

    @Nullable
    <T> T getMemory(@NotNull MemoryKey<T> var1);

    <T> void setMemory(@NotNull MemoryKey<T> var1, @Nullable T var2);

    @Nullable
    Sound getHurtSound();

    @Nullable
    Sound getDeathSound();

    @NotNull
    Sound getFallDamageSound(int var1);

    @NotNull
    Sound getFallDamageSoundSmall();

    @NotNull
    Sound getFallDamageSoundBig();

    @NotNull
    Sound getDrinkingSound(@NotNull ItemStack var1);

    @NotNull
    Sound getEatingSound(@NotNull ItemStack var1);

    boolean canBreatheUnderwater();

    @Deprecated(since = "1.20.5", forRemoval = true)
    @NotNull
    @Contract("-> fail")
    EntityCategory getCategory();

    @Deprecated
    default @NonNegative int getArrowsStuck() {
        return this.getArrowsInBody();
    }

    @Deprecated
    default void setArrowsStuck(@NonNegative int arrows) {
        this.setArrowsInBody(arrows, true);
    }

    @Deprecated(since = "1.21.9")
    default int getShieldBlockingDelay() {
        return 5;
    }

    @Deprecated(since = "1.21.9")
    default void setShieldBlockingDelay(int delay) {
    }

    float getSidewaysMovement();

    float getUpwardsMovement();

    float getForwardsMovement();

    @Experimental
    void startUsingItem(@NotNull EquipmentSlot var1);

    @Experimental
    void completeUsingActiveItem();

    @NotNull ItemStack getActiveItem();

    void clearActiveItem();

    int getActiveItemRemainingTime();

    void setActiveItemRemainingTime(@Range(from = 0L, to = 2147483647L) int var1);

    boolean hasActiveItem();

    int getActiveItemUsedTime();

    @NotNull EquipmentSlot getActiveItemHand();

    @Obsolete(since = "1.20.4")
    default int getItemUseRemainingTime() {
        return this.getActiveItemRemainingTime();
    }

    @Obsolete(since = "1.20.4")
    default int getHandRaisedTime() {
        return this.getActiveItemUsedTime();
    }

    @Obsolete(since = "1.20.4")
    default boolean isHandRaised() {
        return this.hasActiveItem();
    }

    @NotNull
    @Obsolete(since = "1.20.4")
    default EquipmentSlot getHandRaised() {
        return this.getActiveItemHand();
    }

    boolean isJumping();

    void setJumping(boolean var1);

    default void playPickupItemAnimation(@NotNull Item item) {
        this.playPickupItemAnimation(item, item.getItemStack().getAmount());
    }

    void playPickupItemAnimation(@NotNull Item var1, int var2);

    float getHurtDirection();

    @Deprecated
    void setHurtDirection(float var1);

    default void swingHand(@NotNull EquipmentSlot hand) {
        Preconditions.checkArgument(hand != null && hand.isHand(), String.format("Expected a valid hand, got \"%s\" instead!", hand));
        if (hand == EquipmentSlot.HAND) {
            this.swingMainHand();
        } else {
            this.swingOffHand();
        }
    }

    void knockback(double var1, double var3, double var5);

    void broadcastSlotBreak(@NotNull EquipmentSlot var1);

    void broadcastSlotBreak(@NotNull EquipmentSlot var1, @NotNull Collection<Player> var2);

    @NotNull
    ItemStack damageItemStack(@NotNull ItemStack var1, int var2);

    void damageItemStack(@NotNull EquipmentSlot var1, int var2);

    float getBodyYaw();

    void setBodyYaw(float var1);

    boolean canUseEquipmentSlot(@NotNull EquipmentSlot var1);

    @Experimental
    @NotNull
    CombatTracker getCombatTracker();

    void setWaypointStyle(@Nullable Key var1);

    void setWaypointColor(@Nullable Color var1);

    @NotNull
    Key getWaypointStyle();

    @Nullable
    Color getWaypointColor();
}
