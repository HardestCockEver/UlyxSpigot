package org.bukkit.entity;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.function.Consumer;
import net.kyori.adventure.key.Key;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.ApiStatus.Obsolete;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public interface HumanEntity extends LivingEntity, AnimalTamer, InventoryHolder {
    @Override
    EntityEquipment getEquipment();

    @Override
    String getName();

    PlayerInventory getInventory();

    Inventory getEnderChest();

    MainHand getMainHand();

    @Deprecated(forRemoval = true, since = "1.21")
    boolean setWindowProperty(InventoryView.Property var1, int var2);

    int getEnchantmentSeed();

    void setEnchantmentSeed(int var1);

    InventoryView getOpenInventory();

    @Nullable InventoryView openInventory(Inventory var1);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openWorkbench(@Nullable Location var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openEnchanting(@Nullable Location var1, boolean var2);

    void openInventory(InventoryView var1);

    @Deprecated(since = "1.21.4")
    default @Nullable InventoryView openMerchant(Villager trader, boolean force) {
        return this.openMerchant((Merchant)trader, force);
    }

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openMerchant(Merchant var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openAnvil(@Nullable Location var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openCartographyTable(@Nullable Location var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openGrindstone(@Nullable Location var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openLoom(@Nullable Location var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openSmithingTable(@Nullable Location var1, boolean var2);

    @Deprecated(since = "1.21.4")
    @Nullable InventoryView openStonecutter(@Nullable Location var1, boolean var2);

    default void closeInventory() {
        this.closeInventory(InventoryCloseEvent.Reason.PLUGIN);
    }

    void closeInventory(InventoryCloseEvent.Reason var1);

    @Deprecated(since = "1.9")
    ItemStack getItemInHand();

    @Deprecated(since = "1.9")
    void setItemInHand(@Nullable ItemStack var1);

    ItemStack getItemOnCursor();

    void setItemOnCursor(@Nullable ItemStack var1);

    boolean hasCooldown(Material var1);

    int getCooldown(Material var1);

    default void setCooldown(Material material, int ticks) {
        this.setCooldown(ItemStack.of(material), ticks);
    }

    @Override
    void setHurtDirection(float var1);

    boolean isDeeplySleeping();

    boolean hasCooldown(ItemStack var1);

    int getCooldown(ItemStack var1);

    void setCooldown(ItemStack var1, int var2);

    int getCooldown(Key var1);

    void setCooldown(Key var1, int var2);

    int getSleepTicks();

    @Deprecated(since = "1.21.4")
    default @Nullable Location getPotentialBedLocation() {
        return this.getPotentialRespawnLocation();
    }

    @Deprecated(since = "1.21.5")
    @Nullable Location getPotentialRespawnLocation();

    @Nullable FishHook getFishHook();

    boolean sleep(Location var1, boolean var2);

    void wakeup(boolean var1);

    void startRiptideAttack(int var1, float var2, @Nullable ItemStack var3);

    Location getBedLocation();

    GameMode getGameMode();

    void setGameMode(GameMode var1);

    boolean isBlocking();

    @Obsolete(since = "1.20.4")
    @Override
    boolean isHandRaised();

    int getExpToLevel();

    @Nullable Entity releaseLeftShoulderEntity();

    @Nullable Entity releaseRightShoulderEntity();

    float getAttackCooldown();

    default boolean discoverRecipe(NamespacedKey recipe) {
        return this.discoverRecipes(Arrays.asList(recipe)) != 0;
    }

    int discoverRecipes(Collection<NamespacedKey> var1);

    default boolean undiscoverRecipe(NamespacedKey recipe) {
        return this.undiscoverRecipes(Arrays.asList(recipe)) != 0;
    }

    int undiscoverRecipes(Collection<NamespacedKey> var1);

    boolean hasDiscoveredRecipe(NamespacedKey var1);

    Set<NamespacedKey> getDiscoveredRecipes();

    @Deprecated(since = "1.12")
    @Nullable Entity getShoulderEntityLeft();

    @Deprecated(since = "1.12")
    void setShoulderEntityLeft(@Nullable Entity var1);

    @Deprecated(since = "1.12")
    @Nullable Entity getShoulderEntityRight();

    @Deprecated(since = "1.12")
    void setShoulderEntityRight(@Nullable Entity var1);

    @Deprecated
    default void openSign(Sign sign) {
        this.openSign(sign, Side.FRONT);
    }

    void openSign(Sign var1, Side var2);

    @Obsolete(since = "1.21.4")
    boolean dropItem(boolean var1);

    default @Nullable Item dropItem(int slot) {
        return this.dropItem(slot, Integer.MAX_VALUE);
    }

    default @Nullable Item dropItem(int slot, int amount) {
        return this.dropItem(slot, amount, false, null);
    }

    @Nullable Item dropItem(int var1, int var2, boolean var3, @Nullable Consumer<Item> var4);

    default @Nullable Item dropItem(EquipmentSlot slot) {
        return this.dropItem(slot, Integer.MAX_VALUE);
    }

    default @Nullable Item dropItem(EquipmentSlot slot, int amount) {
        return this.dropItem(slot, amount, false, null);
    }

    @Nullable Item dropItem(EquipmentSlot var1, int var2, boolean var3, @Nullable Consumer<Item> var4);

    default @Nullable Item dropItem(ItemStack itemStack) {
        return this.dropItem(itemStack, false, null);
    }

    @Nullable Item dropItem(ItemStack var1, boolean var2, @Nullable Consumer<Item> var3);

    float getExhaustion();

    void setExhaustion(float var1);

    float getSaturation();

    void setSaturation(float var1);

    int getFoodLevel();

    void setFoodLevel(int var1);

    int getSaturatedRegenRate();

    void setSaturatedRegenRate(int var1);

    int getUnsaturatedRegenRate();

    void setUnsaturatedRegenRate(int var1);

    int getStarvationRate();

    void setStarvationRate(int var1);

    @Nullable Location getLastDeathLocation();

    void setLastDeathLocation(@Nullable Location var1);

    @Nullable Firework fireworkBoost(ItemStack var1);
}
