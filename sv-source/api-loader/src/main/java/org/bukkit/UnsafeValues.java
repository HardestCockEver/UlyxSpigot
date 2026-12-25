package org.bukkit;

import com.destroystokyo.paper.util.VersionFetcher;
import com.google.common.collect.Multimap;
import com.google.gson.JsonObject;
import io.papermc.paper.entity.EntitySerializationFlag;
import io.papermc.paper.inventory.tooltip.TooltipContext;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.registry.RegistryKey;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent.ShowItem;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.advancement.Advancement;
import org.bukkit.attribute.Attributable;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.CreativeCategory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.MaterialData;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(since = "1.7.2")
public interface UnsafeValues {
    ComponentFlattener componentFlattener();

    @Deprecated(forRemoval = true)
    PlainComponentSerializer plainComponentSerializer();

    @Deprecated(forRemoval = true)
    PlainTextComponentSerializer plainTextSerializer();

    @Deprecated(forRemoval = true)
    GsonComponentSerializer gsonComponentSerializer();

    @Deprecated(forRemoval = true)
    GsonComponentSerializer colorDownsamplingGsonComponentSerializer();

    @Deprecated(forRemoval = true)
    LegacyComponentSerializer legacyComponentSerializer();

    Component resolveWithContext(Component var1, CommandSender var2, Entity var3, boolean var4) throws IOException;

    Material toLegacy(Material var1);

    Material fromLegacy(Material var1);

    Material fromLegacy(MaterialData var1);

    Material fromLegacy(MaterialData var1, boolean var2);

    BlockData fromLegacy(Material var1, byte var2);

    Material getMaterial(String var1, int var2);

    int getDataVersion();

    ItemStack modifyItemStack(ItemStack var1, String var2);

    void checkSupported(PluginDescriptionFile var1) throws InvalidPluginException;

    byte[] processClass(PluginDescriptionFile var1, String var2, byte[] var3);

    Advancement loadAdvancement(NamespacedKey var1, String var2);

    boolean removeAdvancement(NamespacedKey var1);

    @Deprecated(since = "1.21", forRemoval = true)
    Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(Material var1, EquipmentSlot var2);

    @Deprecated(since = "1.21", forRemoval = true)
    CreativeCategory getCreativeCategory(Material var1);

    @Deprecated(since = "1.21", forRemoval = true)
    String getBlockTranslationKey(Material var1);

    @Deprecated(since = "1.21", forRemoval = true)
    String getItemTranslationKey(Material var1);

    String getTranslationKey(EntityType var1);

    String getTranslationKey(ItemStack var1);

    @Deprecated(since = "1.21.3", forRemoval = true)
    String getTranslationKey(Attribute var1);

    @Deprecated(since = "1.20.2", forRemoval = true)
    @Internal
    PotionType.InternalPotionData getInternalPotionData(NamespacedKey var1);

    @Internal
    @NotNull
    DamageSource.Builder createDamageSourceBuilder(@NotNull DamageType var1);

    @Internal
    String get(Class<?> var1, String var2);

    @Internal
    @Nullable
    <B extends Keyed> B get(RegistryKey<B> var1, NamespacedKey var2);

    @Deprecated(forRemoval = true)
    boolean isSupportedApiVersion(String var1);

    @Deprecated(forRemoval = true)
    static boolean isLegacyPlugin(Plugin plugin) {
        return !Bukkit.getUnsafe().isSupportedApiVersion(plugin.getDescription().getAPIVersion());
    }

    default VersionFetcher getVersionFetcher() {
        return new VersionFetcher.DummyVersionFetcher();
    }

    byte[] serializeItem(ItemStack var1);

    ItemStack deserializeItem(byte[] var1);

    @NotNull
    JsonObject serializeItemAsJson(@NotNull ItemStack var1);

    @NotNull
    ItemStack deserializeItemFromJson(@NotNull JsonObject var1) throws IllegalArgumentException;

    default byte @NotNull [] serializeEntity(@NotNull Entity entity) {
        return this.serializeEntity(entity);
    }

    byte @NotNull [] serializeEntity(@NotNull Entity var1, @NotNull EntitySerializationFlag... var2);

    @NotNull
    default Entity deserializeEntity(byte @NotNull [] data, @NotNull World world) {
        return this.deserializeEntity(data, world, false);
    }

    @NotNull
    default Entity deserializeEntity(byte @NotNull [] data, @NotNull World world, boolean preserveUUID) {
        return this.deserializeEntity(data, world, preserveUUID, false);
    }

    @NotNull
    Entity deserializeEntity(byte @NotNull [] var1, @NotNull World var2, boolean var3, boolean var4);

    int nextEntityId();

    @NotNull
    String getMainLevelName();

    int getProtocolVersion();

    boolean isValidRepairItemStack(@NotNull ItemStack var1, @NotNull ItemStack var2);

    boolean hasDefaultEntityAttributes(@NotNull NamespacedKey var1);

    @NotNull
    Attributable getDefaultEntityAttributes(@NotNull NamespacedKey var1);

    @Deprecated(since = "1.21.3", forRemoval = true)
    @NotNull
    NamespacedKey getBiomeKey(RegionAccessor var1, int var2, int var3, int var4);

    @Deprecated(since = "1.21.3", forRemoval = true)
    void setBiomeKey(RegionAccessor var1, int var2, int var3, int var4, NamespacedKey var5);

    String getStatisticCriteriaKey(@NotNull Statistic var1);

    @Deprecated(since = "1.21.4")
    @Nullable
    Color getSpawnEggLayerColor(EntityType var1, int var2);

    @Internal
    LifecycleEventManager<Plugin> createPluginLifecycleEventManager(JavaPlugin var1, BooleanSupplier var2);

    @NotNull
    List<Component> computeTooltipLines(@NotNull ItemStack var1, @NotNull TooltipContext var2, @Nullable Player var3);

    ItemStack createEmptyStack();

    @NotNull
    Map<String, Object> serializeStack(ItemStack var1);

    @NotNull
    ItemStack deserializeStack(@NotNull Map<String, Object> var1);

    @NotNull
    ItemStack deserializeItemHover(@NotNull ShowItem var1);
}
