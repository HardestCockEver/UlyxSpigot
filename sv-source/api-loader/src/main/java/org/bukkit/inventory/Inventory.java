package org.bukkit.inventory;

import java.util.HashMap;
import java.util.List;
import java.util.ListIterator;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.InventoryType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Inventory extends Iterable<ItemStack> {
    int getSize();

    int getMaxStackSize();

    void setMaxStackSize(int var1);

    @Nullable
    ItemStack getItem(int var1);

    void setItem(int var1, @Nullable ItemStack var2);

    @NotNull
    HashMap<Integer, ItemStack> addItem(@NotNull ItemStack... var1) throws IllegalArgumentException;

    @NotNull
    HashMap<Integer, ItemStack> removeItem(@NotNull ItemStack... var1) throws IllegalArgumentException;

    @NotNull
    HashMap<Integer, ItemStack> removeItemAnySlot(@NotNull ItemStack... var1) throws IllegalArgumentException;

    @Nullable
    ItemStack @NotNull [] getContents();

    void setContents(@Nullable ItemStack @NotNull [] var1) throws IllegalArgumentException;

    @Nullable
    ItemStack @NotNull [] getStorageContents();

    void setStorageContents(@Nullable ItemStack @NotNull [] var1) throws IllegalArgumentException;

    boolean contains(@NotNull Material var1) throws IllegalArgumentException;

    @Contract("null -> false")
    boolean contains(@Nullable ItemStack var1);

    boolean contains(@NotNull Material var1, int var2) throws IllegalArgumentException;

    @Contract("null, _ -> false")
    boolean contains(@Nullable ItemStack var1, int var2);

    @Contract("null, _ -> false")
    boolean containsAtLeast(@Nullable ItemStack var1, int var2);

    @NotNull
    HashMap<Integer, ? extends ItemStack> all(@NotNull Material var1) throws IllegalArgumentException;

    @NotNull
    HashMap<Integer, ? extends ItemStack> all(@Nullable ItemStack var1);

    int first(@NotNull Material var1) throws IllegalArgumentException;

    int first(@NotNull ItemStack var1);

    int firstEmpty();

    boolean isEmpty();

    void remove(@NotNull Material var1) throws IllegalArgumentException;

    void remove(@NotNull ItemStack var1);

    void clear(int var1);

    void clear();

    int close();

    @NotNull
    List<HumanEntity> getViewers();

    @NotNull
    InventoryType getType();

    @Nullable
    InventoryHolder getHolder();

    @Nullable
    InventoryHolder getHolder(boolean var1);

    @NotNull
    ListIterator<ItemStack> iterator();

    @NotNull
    ListIterator<ItemStack> iterator(int var1);

    @Nullable
    Location getLocation();
}
