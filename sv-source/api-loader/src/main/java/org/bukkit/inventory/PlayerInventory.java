package org.bukkit.inventory;

import org.bukkit.entity.HumanEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface PlayerInventory extends Inventory {
    @Nullable
    ItemStack @NotNull [] getArmorContents();

    @Nullable
    ItemStack @NotNull [] getExtraContents();

    @Nullable
    ItemStack getHelmet();

    @Nullable
    ItemStack getChestplate();

    @Nullable
    ItemStack getLeggings();

    @Nullable
    ItemStack getBoots();

    @Override
    void setItem(int var1, @Nullable ItemStack var2);

    void setItem(@NotNull EquipmentSlot var1, @Nullable ItemStack var2);

    @NotNull
    ItemStack getItem(@NotNull EquipmentSlot var1);

    void setArmorContents(@Nullable ItemStack @NotNull [] var1);

    void setExtraContents(@Nullable ItemStack @NotNull [] var1);

    void setHelmet(@Nullable ItemStack var1);

    void setChestplate(@Nullable ItemStack var1);

    void setLeggings(@Nullable ItemStack var1);

    void setBoots(@Nullable ItemStack var1);

    @NotNull
    ItemStack getItemInMainHand();

    void setItemInMainHand(@Nullable ItemStack var1);

    @NotNull
    ItemStack getItemInOffHand();

    void setItemInOffHand(@Nullable ItemStack var1);

    @Deprecated(since = "1.9")
    @NotNull
    ItemStack getItemInHand();

    @Deprecated(since = "1.9")
    void setItemInHand(@Nullable ItemStack var1);

    int getHeldItemSlot();

    void setHeldItemSlot(int var1);

    @Nullable
    HumanEntity getHolder();
}
