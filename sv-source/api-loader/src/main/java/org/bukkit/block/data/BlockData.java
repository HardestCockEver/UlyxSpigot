package org.bukkit.block.data;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundGroup;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BlockData extends Cloneable {
    @NotNull
    Material getMaterial();

    @NotNull
    String getAsString();

    @NotNull
    String getAsString(boolean var1);

    @NotNull
    BlockData merge(@NotNull BlockData var1);

    boolean matches(@Nullable BlockData var1);

    @NotNull
    BlockData clone();

    @NotNull
    SoundGroup getSoundGroup();

    int getLightEmission();

    boolean isOccluding();

    boolean requiresCorrectToolForDrops();

    boolean isPreferredTool(@NotNull ItemStack var1);

    @NotNull
    PistonMoveReaction getPistonMoveReaction();

    boolean isSupported(@NotNull Block var1);

    boolean isSupported(@NotNull Location var1);

    boolean isFaceSturdy(@NotNull BlockFace var1, @NotNull BlockSupport var2);

    @NotNull
    VoxelShape getCollisionShape(@NotNull Location var1);

    @NotNull
    Color getMapColor();

    @NotNull
    Material getPlacementMaterial();

    void rotate(@NotNull StructureRotation var1);

    void mirror(@NotNull Mirror var1);

    void copyTo(@NotNull BlockData var1);

    @NotNull
    BlockState createBlockState();

    default float getDestroySpeed(@NotNull ItemStack itemStack) {
        return this.getDestroySpeed(itemStack, false);
    }

    float getDestroySpeed(@NotNull ItemStack var1, boolean var2);

    boolean isRandomlyTicked();

    boolean isReplaceable();
}
