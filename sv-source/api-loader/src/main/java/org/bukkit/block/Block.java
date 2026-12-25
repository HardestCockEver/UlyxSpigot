package org.bukkit.block;

import com.destroystokyo.paper.block.BlockSoundGroup;
import java.util.Collection;
import org.bukkit.Chunk;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundGroup;
import org.bukkit.Translatable;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.Metadatable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.bukkit.util.VoxelShape;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Block extends Metadatable, Translatable, net.kyori.adventure.translation.Translatable {
    @Deprecated(since = "1.6.2", forRemoval = true)
    byte getData();

    @NotNull
    BlockData getBlockData();

    @NotNull
    Block getRelative(int var1, int var2, int var3);

    @NotNull
    Block getRelative(@NotNull BlockFace var1);

    @NotNull
    Block getRelative(@NotNull BlockFace var1, int var2);

    @NotNull
    Material getType();

    byte getLightLevel();

    byte getLightFromSky();

    byte getLightFromBlocks();

    @NotNull
    World getWorld();

    int getX();

    int getY();

    int getZ();

    @Deprecated(since = "1.18.1")
    default long getBlockKey() {
        return getBlockKey(this.getX(), this.getY(), this.getZ());
    }

    @Deprecated(since = "1.18.1")
    static long getBlockKey(int x, int y, int z) {
        return x & 134217727L | (z & 134217727L) << 27 | (long)y << 54;
    }

    @Deprecated(since = "1.18.1")
    static int getBlockKeyX(long packed) {
        return (int)(packed << 37 >> 37);
    }

    @Deprecated(since = "1.18.1")
    static int getBlockKeyY(long packed) {
        return (int)(packed >> 54);
    }

    @Deprecated(since = "1.18.1")
    static int getBlockKeyZ(long packed) {
        return (int)(packed << 10 >> 37);
    }

    @Deprecated(since = "1.21", forRemoval = true)
    boolean isValidTool(@NotNull ItemStack var1);

    @NotNull
    Location getLocation();

    @Contract("null -> null; !null -> !null")
    @Nullable
    Location getLocation(@Nullable Location var1);

    @NotNull
    Chunk getChunk();

    void setBlockData(@NotNull BlockData var1);

    void setBlockData(@NotNull BlockData var1, boolean var2);

    void setType(@NotNull Material var1);

    void setType(@NotNull Material var1, boolean var2);

    @Nullable
    BlockFace getFace(@NotNull Block var1);

    @NotNull
    BlockState getState();

    @NotNull
    BlockState getState(boolean var1);

    @NotNull
    Biome getBiome();

    @NotNull
    Biome getComputedBiome();

    void setBiome(@NotNull Biome var1);

    boolean isBlockPowered();

    boolean isBlockIndirectlyPowered();

    boolean isBlockFacePowered(@NotNull BlockFace var1);

    boolean isBlockFaceIndirectlyPowered(@NotNull BlockFace var1);

    int getBlockPower(@NotNull BlockFace var1);

    int getBlockPower();

    boolean isEmpty();

    boolean isLiquid();

    boolean isBuildable();

    boolean isBurnable();

    boolean isReplaceable();

    boolean isSolid();

    boolean isCollidable();

    double getTemperature();

    double getHumidity();

    @NotNull
    PistonMoveReaction getPistonMoveReaction();

    boolean breakNaturally();

    boolean breakNaturally(@Nullable ItemStack var1);

    default boolean breakNaturally(boolean triggerEffect) {
        return this.breakNaturally(triggerEffect, false);
    }

    boolean breakNaturally(boolean var1, boolean var2);

    default boolean breakNaturally(@NotNull ItemStack tool, boolean triggerEffect) {
        return this.breakNaturally(tool, triggerEffect, false);
    }

    boolean breakNaturally(@NotNull ItemStack var1, boolean var2, boolean var3);

    boolean breakNaturally(@NotNull ItemStack var1, boolean var2, boolean var3, boolean var4);

    void tick();

    void fluidTick();

    void randomTick();

    boolean applyBoneMeal(@NotNull BlockFace var1);

    @NotNull
    Collection<ItemStack> getDrops();

    @NotNull
    Collection<ItemStack> getDrops(@Nullable ItemStack var1);

    @NotNull
    Collection<ItemStack> getDrops(@Nullable ItemStack var1, @Nullable Entity var2);

    boolean isPreferredTool(@NotNull ItemStack var1);

    float getBreakSpeed(@NotNull Player var1);

    boolean isPassable();

    @Nullable
    RayTraceResult rayTrace(@NotNull Location var1, @NotNull Vector var2, double var3, @NotNull FluidCollisionMode var5);

    @NotNull
    BoundingBox getBoundingBox();

    @NotNull
    VoxelShape getCollisionShape();

    boolean canPlace(@NotNull BlockData var1);

    @Deprecated(forRemoval = true, since = "1.18.2")
    @NotNull
    BlockSoundGroup getSoundGroup();

    @NotNull
    SoundGroup getBlockSoundGroup();

    @Deprecated(forRemoval = true)
    @NotNull
    @Override
    String getTranslationKey();

    default float getDestroySpeed(@NotNull ItemStack itemStack) {
        return this.getBlockData().getDestroySpeed(itemStack);
    }

    default float getDestroySpeed(@NotNull ItemStack itemStack, boolean considerEnchants) {
        return this.getBlockData().getDestroySpeed(itemStack, considerEnchants);
    }

    boolean isSuffocating();
}
