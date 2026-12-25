package org.bukkit.entity;

import io.papermc.paper.math.Rotations;
import java.util.Set;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.EulerAngle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ArmorStand extends LivingEntity {
    @Deprecated(since = "1.15.2")
    @NotNull
    ItemStack getItemInHand();

    @Deprecated(since = "1.15.2")
    void setItemInHand(@Nullable ItemStack var1);

    @Deprecated(since = "1.15.2")
    @NotNull
    ItemStack getBoots();

    @Deprecated(since = "1.15.2")
    void setBoots(@Nullable ItemStack var1);

    @Deprecated(since = "1.15.2")
    @NotNull
    ItemStack getLeggings();

    @Deprecated(since = "1.15.2")
    void setLeggings(@Nullable ItemStack var1);

    @Deprecated(since = "1.15.2")
    @NotNull
    ItemStack getChestplate();

    @Deprecated(since = "1.15.2")
    void setChestplate(@Nullable ItemStack var1);

    @Deprecated(since = "1.15.2")
    @NotNull
    ItemStack getHelmet();

    @Deprecated(since = "1.15.2")
    void setHelmet(@Nullable ItemStack var1);

    @NotNull
    EulerAngle getBodyPose();

    void setBodyPose(@NotNull EulerAngle var1);

    @NotNull
    EulerAngle getLeftArmPose();

    void setLeftArmPose(@NotNull EulerAngle var1);

    @NotNull
    EulerAngle getRightArmPose();

    void setRightArmPose(@NotNull EulerAngle var1);

    @NotNull
    EulerAngle getLeftLegPose();

    void setLeftLegPose(@NotNull EulerAngle var1);

    @NotNull
    EulerAngle getRightLegPose();

    void setRightLegPose(@NotNull EulerAngle var1);

    @NotNull
    EulerAngle getHeadPose();

    void setHeadPose(@NotNull EulerAngle var1);

    boolean hasBasePlate();

    void setBasePlate(boolean var1);

    boolean isVisible();

    void setVisible(boolean var1);

    boolean hasArms();

    void setArms(boolean var1);

    boolean isSmall();

    void setSmall(boolean var1);

    boolean isMarker();

    void setMarker(boolean var1);

    void addEquipmentLock(@NotNull EquipmentSlot var1, @NotNull ArmorStand.LockType var2);

    void removeEquipmentLock(@NotNull EquipmentSlot var1, @NotNull ArmorStand.LockType var2);

    boolean hasEquipmentLock(@NotNull EquipmentSlot var1, @NotNull ArmorStand.LockType var2);

    boolean canMove();

    void setCanMove(boolean var1);

    @Override
    @NotNull EntityEquipment getEquipment();

    boolean canTick();

    void setCanTick(boolean var1);

    @NotNull
    ItemStack getItem(@NotNull EquipmentSlot var1);

    void setItem(@NotNull EquipmentSlot var1, @Nullable ItemStack var2);

    @NotNull
    Set<EquipmentSlot> getDisabledSlots();

    void setDisabledSlots(@NotNull EquipmentSlot... var1);

    void addDisabledSlots(@NotNull EquipmentSlot... var1);

    void removeDisabledSlots(@NotNull EquipmentSlot... var1);

    boolean isSlotDisabled(@NotNull EquipmentSlot var1);

    @NotNull
    Rotations getBodyRotations();

    void setBodyRotations(@NotNull Rotations var1);

    @NotNull
    Rotations getLeftArmRotations();

    void setLeftArmRotations(@NotNull Rotations var1);

    @NotNull
    Rotations getRightArmRotations();

    void setRightArmRotations(@NotNull Rotations var1);

    @NotNull
    Rotations getLeftLegRotations();

    void setLeftLegRotations(@NotNull Rotations var1);

    @NotNull
    Rotations getRightLegRotations();

    void setRightLegRotations(@NotNull Rotations var1);

    @NotNull
    Rotations getHeadRotations();

    void setHeadRotations(@NotNull Rotations var1);

    public static enum LockType {
        ADDING_OR_CHANGING,
        REMOVING_OR_CHANGING,
        ADDING;
    }
}
