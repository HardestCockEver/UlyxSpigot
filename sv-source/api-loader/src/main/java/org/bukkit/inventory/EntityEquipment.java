package org.bukkit.inventory;

import org.bukkit.UndefinedNullability;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface EntityEquipment {
    void setItem(@NotNull EquipmentSlot var1, @Nullable ItemStack var2);

    void setItem(@NotNull EquipmentSlot var1, @Nullable ItemStack var2, boolean var3);

    @NotNull
    ItemStack getItem(@NotNull EquipmentSlot var1);

    @NotNull
    ItemStack getItemInMainHand();

    void setItemInMainHand(@Nullable ItemStack var1);

    void setItemInMainHand(@Nullable ItemStack var1, boolean var2);

    @NotNull
    ItemStack getItemInOffHand();

    void setItemInOffHand(@Nullable ItemStack var1);

    void setItemInOffHand(@Nullable ItemStack var1, boolean var2);

    @Deprecated(since = "1.9")
    @NotNull
    ItemStack getItemInHand();

    @Deprecated(since = "1.9")
    void setItemInHand(@Nullable ItemStack var1);

    @UndefinedNullability("not null for entities, nullable for players")
    ItemStack getHelmet();

    void setHelmet(@Nullable ItemStack var1);

    void setHelmet(@Nullable ItemStack var1, boolean var2);

    @UndefinedNullability("not null for entities, nullable for players")
    ItemStack getChestplate();

    void setChestplate(@Nullable ItemStack var1);

    void setChestplate(@Nullable ItemStack var1, boolean var2);

    @UndefinedNullability("not null for entities, nullable for players")
    ItemStack getLeggings();

    void setLeggings(@Nullable ItemStack var1);

    void setLeggings(@Nullable ItemStack var1, boolean var2);

    @UndefinedNullability("not null for entities, nullable for players")
    ItemStack getBoots();

    void setBoots(@Nullable ItemStack var1);

    void setBoots(@Nullable ItemStack var1, boolean var2);

    @UndefinedNullability("not null elements for entities, nullable elements for players")
    ItemStack @NotNull [] getArmorContents();

    void setArmorContents(@NotNull ItemStack[] var1);

    void clear();

    @Deprecated(since = "1.9")
    float getItemInHandDropChance();

    @Deprecated(since = "1.9")
    void setItemInHandDropChance(float var1);

    float getItemInMainHandDropChance();

    void setItemInMainHandDropChance(float var1);

    float getItemInOffHandDropChance();

    void setItemInOffHandDropChance(float var1);

    float getHelmetDropChance();

    void setHelmetDropChance(float var1);

    float getChestplateDropChance();

    void setChestplateDropChance(float var1);

    float getLeggingsDropChance();

    void setLeggingsDropChance(float var1);

    float getBootsDropChance();

    void setBootsDropChance(float var1);

    @NotNull
    Entity getHolder();

    float getDropChance(@NotNull EquipmentSlot var1);

    void setDropChance(@NotNull EquipmentSlot var1, float var2);
}
