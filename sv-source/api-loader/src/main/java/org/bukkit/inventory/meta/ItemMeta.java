package org.bukkit.inventory.meta;

import com.destroystokyo.paper.Namespaced;
import com.google.common.collect.Multimap;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.inventory.meta.components.JukeboxPlayableComponent;
import org.bukkit.inventory.meta.components.ToolComponent;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.inventory.meta.tags.CustomItemTagContainer;
import org.bukkit.persistence.PersistentDataHolder;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;

public interface ItemMeta extends Cloneable, ConfigurationSerializable, PersistentDataHolder {
    boolean hasCustomName();

    @Nullable Component customName();

    void customName(@Nullable Component var1);

    @Obsolete(since = "1.21.4")
    default boolean hasDisplayName() {
        return this.hasCustomName();
    }

    @Obsolete(since = "1.21.4")
    default @Nullable Component displayName() {
        return this.customName();
    }

    @Obsolete(since = "1.21.4")
    default void displayName(@Nullable Component displayName) {
        this.customName(displayName);
    }

    @Deprecated
    @NotNull
    String getDisplayName();

    @Deprecated
    @NotNull
    BaseComponent[] getDisplayNameComponent();

    @Deprecated
    void setDisplayName(@Nullable String var1);

    @Deprecated
    void setDisplayNameComponent(@Nullable BaseComponent[] var1);

    boolean hasItemName();

    @NotNull
    Component itemName();

    void itemName(@Nullable Component var1);

    @Deprecated
    @NotNull
    String getItemName();

    @Deprecated
    void setItemName(@Nullable String var1);

    @Deprecated(since = "1.20.5", forRemoval = true)
    boolean hasLocalizedName();

    @Deprecated(since = "1.20.5", forRemoval = true)
    @NotNull
    String getLocalizedName();

    @Deprecated(since = "1.20.5", forRemoval = true)
    void setLocalizedName(@Nullable String var1);

    boolean hasLore();

    @Nullable
    List<Component> lore();

    void lore(@Nullable List<? extends Component> var1);

    @Deprecated
    @Nullable
    List<String> getLore();

    @Deprecated
    @Nullable
    List<BaseComponent[]> getLoreComponents();

    @Deprecated
    void setLore(@Nullable List<String> var1);

    @Deprecated
    void setLoreComponents(@Nullable List<BaseComponent[]> var1);

    @Deprecated(since = "1.21.5")
    boolean hasCustomModelData();

    @Deprecated(since = "1.21.5")
    int getCustomModelData();

    @NotNull
    CustomModelDataComponent getCustomModelDataComponent();

    @Deprecated(since = "1.21.5")
    void setCustomModelData(@Nullable Integer var1);

    boolean hasCustomModelDataComponent();

    void setCustomModelDataComponent(@Nullable CustomModelDataComponent var1);

    boolean hasEnchantable();

    int getEnchantable();

    void setEnchantable(@Nullable Integer var1);

    boolean hasEnchants();

    boolean hasEnchant(@NotNull Enchantment var1);

    int getEnchantLevel(@NotNull Enchantment var1);

    @NotNull
    Map<Enchantment, Integer> getEnchants();

    boolean addEnchant(@NotNull Enchantment var1, int var2, boolean var3);

    boolean removeEnchant(@NotNull Enchantment var1);

    void removeEnchantments();

    boolean hasConflictingEnchant(@NotNull Enchantment var1);

    void addItemFlags(@NotNull ItemFlag... var1);

    void removeItemFlags(@NotNull ItemFlag... var1);

    @NotNull
    Set<ItemFlag> getItemFlags();

    boolean hasItemFlag(@NotNull ItemFlag var1);

    boolean isHideTooltip();

    void setHideTooltip(boolean var1);

    boolean hasTooltipStyle();

    @Nullable
    NamespacedKey getTooltipStyle();

    void setTooltipStyle(@Nullable NamespacedKey var1);

    boolean hasItemModel();

    @Nullable
    NamespacedKey getItemModel();

    void setItemModel(@Nullable NamespacedKey var1);

    boolean isUnbreakable();

    void setUnbreakable(boolean var1);

    boolean hasEnchantmentGlintOverride();

    @NotNull
    Boolean getEnchantmentGlintOverride();

    void setEnchantmentGlintOverride(@Nullable Boolean var1);

    boolean isGlider();

    void setGlider(boolean var1);

    @Deprecated(since = "1.21.2")
    boolean isFireResistant();

    @Deprecated(since = "1.21.2")
    void setFireResistant(boolean var1);

    boolean hasDamageResistant();

    @Nullable
    Tag<DamageType> getDamageResistant();

    void setDamageResistant(@Nullable Tag<DamageType> var1);

    boolean hasMaxStackSize();

    int getMaxStackSize();

    void setMaxStackSize(@Nullable Integer var1);

    boolean hasRarity();

    @NotNull
    ItemRarity getRarity();

    void setRarity(@Nullable ItemRarity var1);

    boolean hasUseRemainder();

    @Nullable
    ItemStack getUseRemainder();

    void setUseRemainder(@Nullable ItemStack var1);

    boolean hasUseCooldown();

    @NotNull
    UseCooldownComponent getUseCooldown();

    void setUseCooldown(@Nullable UseCooldownComponent var1);

    boolean hasFood();

    @NotNull
    FoodComponent getFood();

    void setFood(@Nullable FoodComponent var1);

    boolean hasTool();

    @NotNull
    ToolComponent getTool();

    void setTool(@Nullable ToolComponent var1);

    boolean hasEquippable();

    @NotNull
    EquippableComponent getEquippable();

    void setEquippable(@Nullable EquippableComponent var1);

    boolean hasJukeboxPlayable();

    @NotNull
    JukeboxPlayableComponent getJukeboxPlayable();

    void setJukeboxPlayable(@Nullable JukeboxPlayableComponent var1);

    boolean hasAttributeModifiers();

    @Nullable
    Multimap<Attribute, AttributeModifier> getAttributeModifiers();

    @NotNull
    Multimap<Attribute, AttributeModifier> getAttributeModifiers(@NotNull EquipmentSlot var1);

    @Nullable
    Collection<AttributeModifier> getAttributeModifiers(@NotNull Attribute var1);

    boolean addAttributeModifier(@NotNull Attribute var1, @NotNull AttributeModifier var2);

    void setAttributeModifiers(@Nullable Multimap<Attribute, AttributeModifier> var1);

    boolean removeAttributeModifier(@NotNull Attribute var1);

    boolean removeAttributeModifier(@NotNull EquipmentSlot var1);

    boolean removeAttributeModifier(@NotNull Attribute var1, @NotNull AttributeModifier var2);

    @NotNull
    String getAsString();

    @NotNull
    String getAsComponentString();

    @Deprecated(since = "1.14")
    @NotNull
    CustomItemTagContainer getCustomTagContainer();

    @Internal
    void setVersion(int var1);

    @NotNull
    ItemMeta clone();

    @Deprecated(forRemoval = true, since = "1.14")
    Set<Material> getCanDestroy();

    @Deprecated(forRemoval = true, since = "1.14")
    void setCanDestroy(Set<Material> var1);

    @Deprecated(forRemoval = true, since = "1.14")
    Set<Material> getCanPlaceOn();

    @Deprecated(forRemoval = true, since = "1.14")
    void setCanPlaceOn(Set<Material> var1);

    @Deprecated(forRemoval = true, since = "1.20.6")
    @NotNull
    Set<Namespaced> getDestroyableKeys();

    @Deprecated(forRemoval = true, since = "1.20.6")
    void setDestroyableKeys(@NotNull Collection<Namespaced> var1);

    @Deprecated(forRemoval = true, since = "1.20.6")
    @NotNull
    Set<Namespaced> getPlaceableKeys();

    @Deprecated(forRemoval = true, since = "1.20.6")
    void setPlaceableKeys(@NotNull Collection<Namespaced> var1);

    @Deprecated(forRemoval = true, since = "1.20.6")
    boolean hasPlaceableKeys();

    @Deprecated(forRemoval = true, since = "1.20.6")
    boolean hasDestroyableKeys();
}
