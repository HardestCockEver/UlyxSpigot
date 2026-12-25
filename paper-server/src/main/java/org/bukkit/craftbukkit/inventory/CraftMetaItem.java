package org.bukkit.craftbukkit.inventory;

import com.destroystokyo.paper.Namespaced;
import com.destroystokyo.paper.NamespacedTag;
import com.google.common.base.Preconditions;
import com.google.common.base.Strings;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.ImmutableSortedMap;
import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Lists;
import com.google.common.collect.Multimap;
import com.google.common.collect.SetMultimap;
import com.google.common.collect.Sets;
import com.google.common.collect.ImmutableMap.Builder;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DynamicOps;
import io.papermc.paper.adventure.PaperAdventure;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.chat.BaseComponent;
import net.minecraft.advancements.criterion.BlockPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.HolderSet.Named;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.SnbtPrinterTagVisitor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.EitherHolder;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSongs;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments.Mutable;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.CraftEquipmentSlot;
import org.bukkit.craftbukkit.CraftRegistry;
import org.bukkit.craftbukkit.Overridden;
import org.bukkit.craftbukkit.attribute.CraftAttribute;
import org.bukkit.craftbukkit.attribute.CraftAttributeInstance;
import org.bukkit.craftbukkit.attribute.CraftAttributeMap;
import org.bukkit.craftbukkit.block.CraftBlockType;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.enchantments.CraftEnchantment;
import org.bukkit.craftbukkit.inventory.components.CraftCustomModelDataComponent;
import org.bukkit.craftbukkit.inventory.components.CraftEquippableComponent;
import org.bukkit.craftbukkit.inventory.components.CraftFoodComponent;
import org.bukkit.craftbukkit.inventory.components.CraftJukeboxComponent;
import org.bukkit.craftbukkit.inventory.components.CraftToolComponent;
import org.bukkit.craftbukkit.inventory.components.CraftUseCooldownComponent;
import org.bukkit.craftbukkit.inventory.tags.DeprecatedCustomTagContainer;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer;
import org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry;
import org.bukkit.craftbukkit.tag.CraftDamageTag;
import org.bukkit.craftbukkit.util.CraftChatMessage;
import org.bukkit.craftbukkit.util.CraftMagicNumbers;
import org.bukkit.craftbukkit.util.CraftNBTTagConfigSerializer;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockDataMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.inventory.meta.components.JukeboxPlayableComponent;
import org.bukkit.inventory.meta.components.ToolComponent;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.inventory.meta.tags.CustomItemTagContainer;
import org.bukkit.persistence.PersistentDataContainer;
import org.jetbrains.annotations.VisibleForTesting;
import org.slf4j.Logger;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaItem implements ItemMeta, Damageable, Repairable, BlockDataMeta {
    static final Logger LOGGER = LogUtils.getLogger();
    static final CraftMetaItem.ItemMetaKeyType<net.minecraft.network.chat.Component> NAME = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.CUSTOM_NAME, "display-name"
    );
    static final CraftMetaItem.ItemMetaKeyType<net.minecraft.network.chat.Component> ITEM_NAME = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.ITEM_NAME, "item-name"
    );
    static final CraftMetaItem.ItemMetaKeyType<ItemLore> LORE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.LORE, "lore");
    static final CraftMetaItem.ItemMetaKeyType<CustomModelData> CUSTOM_MODEL_DATA = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.CUSTOM_MODEL_DATA, "custom-model-data"
    );
    static final CraftMetaItem.ItemMetaKeyType<Enchantable> ENCHANTABLE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.ENCHANTABLE, "enchantable");
    static final CraftMetaItem.ItemMetaKeyType<ItemEnchantments> ENCHANTMENTS = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.ENCHANTMENTS, "enchants");
    static final CraftMetaItem.ItemMetaKeyType<Integer> REPAIR = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.REPAIR_COST, "repair-cost");
    static final CraftMetaItem.ItemMetaKeyType<ItemAttributeModifiers> ATTRIBUTES = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.ATTRIBUTE_MODIFIERS, "attribute-modifiers"
    );
    static final CraftMetaItem.ItemMetaKey ATTRIBUTES_IDENTIFIER = new CraftMetaItem.ItemMetaKey("AttributeName");
    static final CraftMetaItem.ItemMetaKey ATTRIBUTES_SLOT = new CraftMetaItem.ItemMetaKey("Slot");
    static final CraftMetaItem.ItemMetaKey HIDEFLAGS = new CraftMetaItem.ItemMetaKey("ItemFlags");
    static final CraftMetaItem.ItemMetaKeyType<TooltipDisplay> TOOLTIP_DISPLAY = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.TOOLTIP_DISPLAY, "tool-tip-display"
    );
    static final CraftMetaItem.ItemMetaKeyType<Identifier> TOOLTIP_STYLE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.TOOLTIP_STYLE, "tool-tip-style");
    static final CraftMetaItem.ItemMetaKeyType<Identifier> ITEM_MODEL = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.ITEM_MODEL, "item-model");
    static final CraftMetaItem.ItemMetaKeyType<Unit> UNBREAKABLE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.UNBREAKABLE, "Unbreakable");
    static final CraftMetaItem.ItemMetaKeyType<Boolean> ENCHANTMENT_GLINT_OVERRIDE = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.ENCHANTMENT_GLINT_OVERRIDE, "enchantment-glint-override"
    );
    static final CraftMetaItem.ItemMetaKeyType<Unit> GLIDER = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.GLIDER, "glider");
    static final CraftMetaItem.ItemMetaKeyType<DamageResistant> DAMAGE_RESISTANT = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.DAMAGE_RESISTANT, "damage-resistant"
    );
    static final CraftMetaItem.ItemMetaKeyType<Integer> MAX_STACK_SIZE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.MAX_STACK_SIZE, "max-stack-size");
    static final CraftMetaItem.ItemMetaKeyType<Rarity> RARITY = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.RARITY, "rarity");
    static final CraftMetaItem.ItemMetaKeyType<UseRemainder> USE_REMAINDER = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.USE_REMAINDER, "use-remainder");
    static final CraftMetaItem.ItemMetaKeyType<UseCooldown> USE_COOLDOWN = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.USE_COOLDOWN, "use-cooldown");
    static final CraftMetaItem.ItemMetaKeyType<FoodProperties> FOOD = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.FOOD, "food");
    static final CraftMetaItem.ItemMetaKeyType<Tool> TOOL = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.TOOL, "tool");
    static final CraftMetaItem.ItemMetaKeyType<Equippable> EQUIPPABLE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.EQUIPPABLE, "equippable");
    static final CraftMetaItem.ItemMetaKeyType<JukeboxPlayable> JUKEBOX_PLAYABLE = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.JUKEBOX_PLAYABLE, "jukebox-playable"
    );
    static final CraftMetaItem.ItemMetaKeyType<Integer> DAMAGE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.DAMAGE, "Damage");
    static final CraftMetaItem.ItemMetaKeyType<Integer> MAX_DAMAGE = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.MAX_DAMAGE, "max-damage");
    static final CraftMetaItem.ItemMetaKeyType<BlockItemStateProperties> BLOCK_DATA = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.BLOCK_STATE, "BlockStateTag"
    );
    static final CraftMetaItem.ItemMetaKeyType<AdventureModePredicate> CAN_PLACE_ON = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.CAN_PLACE_ON);
    static final CraftMetaItem.ItemMetaKeyType<AdventureModePredicate> CAN_BREAK = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.CAN_BREAK);
    static final CraftMetaItem.ItemMetaKey BUKKIT_CUSTOM_TAG = new CraftMetaItem.ItemMetaKey("PublicBukkitValues");
    static final CraftMetaItem.ItemMetaKeyType<CustomData> CUSTOM_DATA = new CraftMetaItem.ItemMetaKeyType<>(DataComponents.CUSTOM_DATA);
    private net.minecraft.network.chat.Component displayName;
    private net.minecraft.network.chat.Component itemName;
    private List<net.minecraft.network.chat.Component> lore;
    private CraftCustomModelDataComponent customModelData;
    private Integer enchantableValue;
    private Map<String, String> blockData;
    private CraftMetaItem.EnchantmentMap enchantments;
    private Multimap<Attribute, AttributeModifier> attributeModifiers;
    private int repairCost;
    @Nullable
    private TooltipDisplay tooltipDisplay;
    private NamespacedKey tooltipStyle;
    private NamespacedKey itemModel;
    private boolean unbreakable;
    private Boolean enchantmentGlintOverride;
    private boolean glider;
    private TagKey<net.minecraft.world.damagesource.DamageType> damageResistant;
    private Integer maxStackSize;
    private ItemRarity rarity;
    private ItemStack useRemainder;
    private CraftUseCooldownComponent useCooldown;
    private CraftFoodComponent food;
    private CraftToolComponent tool;
    private CraftEquippableComponent equippable;
    private CraftJukeboxComponent jukebox;
    private Integer damage;
    private Integer maxDamage;
    private List<BlockPredicate> canPlaceOnPredicates;
    private List<BlockPredicate> canBreakPredicates;
    private static final Set<DataComponentType<?>> HIDDEN_COMPONENTS_PREVIOUSLY = Set.of(
        DataComponents.BANNER_PATTERNS,
        DataComponents.BEES,
        DataComponents.BLOCK_ENTITY_DATA,
        DataComponents.BLOCK_STATE,
        DataComponents.BUNDLE_CONTENTS,
        DataComponents.CHARGED_PROJECTILES,
        DataComponents.CONTAINER,
        DataComponents.CONTAINER_LOOT,
        DataComponents.FIREWORK_EXPLOSION,
        DataComponents.FIREWORKS,
        DataComponents.INSTRUMENT,
        DataComponents.JUKEBOX_PLAYABLE,
        DataComponents.MAP_ID,
        DataComponents.PAINTING_VARIANT,
        DataComponents.POT_DECORATIONS,
        DataComponents.POTION_CONTENTS,
        DataComponents.TROPICAL_FISH_PATTERN,
        DataComponents.WRITTEN_BOOK_CONTENT
    );
    private static final Map<ItemFlag, Set<DataComponentType<?>>> ITEM_FLAG_EQUIVALENTS = ImmutableMap.<ItemFlag, Set<DataComponentType<?>>>builder()
        .put(ItemFlag.HIDE_ATTRIBUTES, Set.of(DataComponents.ATTRIBUTE_MODIFIERS))
        .put(ItemFlag.HIDE_ENCHANTS, Set.of(DataComponents.ENCHANTMENTS))
        .put(ItemFlag.HIDE_STORED_ENCHANTS, Set.of(DataComponents.STORED_ENCHANTMENTS))
        .put(ItemFlag.HIDE_UNBREAKABLE, Set.of(DataComponents.UNBREAKABLE))
        .put(ItemFlag.HIDE_DYE, Set.of(DataComponents.DYED_COLOR))
        .put(ItemFlag.HIDE_ARMOR_TRIM, Set.of(DataComponents.TRIM))
        .put(ItemFlag.HIDE_PLACED_ON, Set.of(DataComponents.CAN_PLACE_ON))
        .put(ItemFlag.HIDE_DESTROYS, Set.of(DataComponents.CAN_BREAK))
        .put(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, HIDDEN_COMPONENTS_PREVIOUSLY)
        .buildOrThrow();
    private static final CraftPersistentDataTypeRegistry DATA_TYPE_REGISTRY = new CraftPersistentDataTypeRegistry();
    private CompoundTag customTag;
    protected net.minecraft.core.component.DataComponentPatch.Builder unhandledTags = DataComponentPatch.builder();
    private Set<DataComponentType<?>> removedTags = Sets.newHashSet();
    private CraftPersistentDataContainer persistentDataContainer = new CraftPersistentDataContainer(DATA_TYPE_REGISTRY);
    private int version = CraftMagicNumbers.INSTANCE.getDataVersion();
    @VisibleForTesting
    public static final Map<Class<? extends CraftMetaItem>, Set<DataComponentType<?>>> HANDLED_DCTS_PER_TYPE = new HashMap<>();
    protected static final Set<DataComponentType<?>> DEFAULT_HANDLED_DCTS = Set.of(
        NAME.TYPE,
        ITEM_NAME.TYPE,
        LORE.TYPE,
        CUSTOM_MODEL_DATA.TYPE,
        ENCHANTABLE.TYPE,
        BLOCK_DATA.TYPE,
        REPAIR.TYPE,
        ENCHANTMENTS.TYPE,
        TOOLTIP_DISPLAY.TYPE,
        TOOLTIP_STYLE.TYPE,
        ITEM_MODEL.TYPE,
        UNBREAKABLE.TYPE,
        ENCHANTMENT_GLINT_OVERRIDE.TYPE,
        GLIDER.TYPE,
        DAMAGE_RESISTANT.TYPE,
        MAX_STACK_SIZE.TYPE,
        RARITY.TYPE,
        USE_REMAINDER.TYPE,
        USE_COOLDOWN.TYPE,
        FOOD.TYPE,
        TOOL.TYPE,
        EQUIPPABLE.TYPE,
        JUKEBOX_PLAYABLE.TYPE,
        DAMAGE.TYPE,
        MAX_DAMAGE.TYPE,
        CUSTOM_DATA.TYPE,
        ATTRIBUTES.TYPE,
        CAN_PLACE_ON.TYPE,
        CAN_BREAK.TYPE
    );

    CraftMetaItem(CraftMetaItem meta) {
        if (meta != null) {
            this.displayName = meta.displayName;
            this.itemName = meta.itemName;
            if (meta.lore != null) {
                this.lore = new ArrayList<>(meta.lore);
            }

            if (meta.hasCustomModelDataComponent()) {
                this.customModelData = new CraftCustomModelDataComponent(meta.customModelData);
            }

            this.enchantableValue = meta.enchantableValue;
            this.blockData = meta.blockData;
            if (meta.enchantments != null) {
                this.enchantments = new CraftMetaItem.EnchantmentMap(meta.enchantments);
            }

            if (meta.attributeModifiers != null) {
                this.attributeModifiers = LinkedHashMultimap.create(meta.attributeModifiers);
            }

            this.repairCost = meta.repairCost;
            if (meta.tooltipDisplay != null) {
                this.tooltipDisplay = new TooltipDisplay(
                    meta.tooltipDisplay.hideTooltip(), new ReferenceLinkedOpenHashSet(meta.tooltipDisplay.hiddenComponents())
                );
            }

            this.tooltipStyle = meta.tooltipStyle;
            this.itemModel = meta.itemModel;
            this.unbreakable = meta.unbreakable;
            this.enchantmentGlintOverride = meta.enchantmentGlintOverride;
            this.glider = meta.glider;
            this.damageResistant = meta.damageResistant;
            this.maxStackSize = meta.maxStackSize;
            this.rarity = meta.rarity;
            if (meta.hasUseRemainder()) {
                this.useRemainder = meta.useRemainder.clone();
            }

            if (meta.hasUseCooldown()) {
                this.useCooldown = new CraftUseCooldownComponent(meta.useCooldown);
            }

            if (meta.hasFood()) {
                this.food = new CraftFoodComponent(meta.food);
            }

            if (meta.hasTool()) {
                this.tool = new CraftToolComponent(meta.tool);
            }

            if (meta.hasEquippable()) {
                this.equippable = new CraftEquippableComponent(meta.equippable);
            }

            if (meta.hasJukeboxPlayable()) {
                this.jukebox = new CraftJukeboxComponent(meta.jukebox);
            }

            this.damage = meta.damage;
            this.maxDamage = meta.maxDamage;
            this.unhandledTags.copy(meta.unhandledTags.build());
            this.removedTags.addAll(meta.removedTags);
            this.persistentDataContainer.putAll(meta.persistentDataContainer.getTagsCloned());
            this.canPlaceOnPredicates = meta.canPlaceOnPredicates;
            this.canBreakPredicates = meta.canBreakPredicates;
            this.customTag = meta.customTag;
            this.version = meta.version;
        }
    }

    CraftMetaItem(DataComponentPatch tag, Set<DataComponentType<?>> extraHandledTags) {
        this.updateFromPatch(tag, extraHandledTags);
    }

    protected final void updateFromPatch(DataComponentPatch tag, Set<DataComponentType<?>> extraHandledTags) {
        getOrEmpty(tag, NAME).ifPresent(component -> this.displayName = component);
        getOrEmpty(tag, ITEM_NAME).ifPresent(component -> this.itemName = component);
        getOrEmpty(tag, LORE).ifPresent(l -> this.lore = new ArrayList<>(l.lines()));
        getOrEmpty(tag, CUSTOM_MODEL_DATA).ifPresent(i -> this.customModelData = new CraftCustomModelDataComponent(i));
        getOrEmpty(tag, ENCHANTABLE).ifPresent(i -> this.enchantableValue = i.value());
        getOrEmpty(tag, BLOCK_DATA).ifPresent(t -> this.blockData = t.properties());
        getOrEmpty(tag, ENCHANTMENTS).ifPresent(en -> this.enchantments = buildEnchantments(en));
        getOrEmpty(tag, ATTRIBUTES).ifPresent(en -> this.attributeModifiers = buildModifiers(en));
        getOrEmpty(tag, REPAIR).ifPresent(i -> this.repairCost = i);
        getOrEmpty(tag, TOOLTIP_DISPLAY)
            .ifPresent(en -> this.tooltipDisplay = new TooltipDisplay(en.hideTooltip(), new ReferenceLinkedOpenHashSet(en.hiddenComponents())));
        getOrEmpty(tag, TOOLTIP_STYLE).ifPresent(keyx -> this.tooltipStyle = CraftNamespacedKey.fromMinecraft(keyx));
        getOrEmpty(tag, ITEM_MODEL).ifPresent(keyx -> this.itemModel = CraftNamespacedKey.fromMinecraft(keyx));
        getOrEmpty(tag, UNBREAKABLE).ifPresent(u -> this.unbreakable = true);
        getOrEmpty(tag, ENCHANTMENT_GLINT_OVERRIDE).ifPresent(override -> this.enchantmentGlintOverride = override);
        getOrEmpty(tag, GLIDER).ifPresent(u -> this.glider = true);
        getOrEmpty(tag, DAMAGE_RESISTANT).ifPresent(tags -> this.damageResistant = tags.types());
        getOrEmpty(tag, MAX_STACK_SIZE).ifPresent(i -> this.maxStackSize = i);
        getOrEmpty(tag, RARITY).ifPresent(enumItemRarity -> this.rarity = ItemRarity.valueOf(enumItemRarity.name()));
        getOrEmpty(tag, USE_REMAINDER).ifPresent(remainder -> this.useRemainder = CraftItemStack.asCraftMirror(remainder.convertInto()));
        getOrEmpty(tag, USE_COOLDOWN).ifPresent(cooldown -> this.useCooldown = new CraftUseCooldownComponent(cooldown));
        getOrEmpty(tag, FOOD).ifPresent(foodInfo -> this.food = new CraftFoodComponent(foodInfo));
        getOrEmpty(tag, TOOL).ifPresent(toolInfo -> this.tool = new CraftToolComponent(toolInfo));
        getOrEmpty(tag, EQUIPPABLE).ifPresent(equippableInfo -> this.equippable = new CraftEquippableComponent(equippableInfo));
        getOrEmpty(tag, JUKEBOX_PLAYABLE).ifPresent(jukeboxPlayable -> this.jukebox = new CraftJukeboxComponent(jukeboxPlayable));
        getOrEmpty(tag, DAMAGE).ifPresent(i -> this.damage = i);
        getOrEmpty(tag, MAX_DAMAGE).ifPresent(i -> this.maxDamage = i);
        getOrEmpty(tag, CUSTOM_DATA).ifPresent(customData -> {
            this.customTag = customData.copyTag();
            CompoundTag customDataTag = this.customTag.getCompoundOrEmpty(BUKKIT_CUSTOM_TAG.NBT);
            if (!customDataTag.isEmpty()) {
                for (Entry<String, net.minecraft.nbt.Tag> entry : customDataTag.entrySet()) {
                    this.persistentDataContainer.put(entry.getKey(), entry.getValue().copy());
                }

                this.customTag.remove(BUKKIT_CUSTOM_TAG.NBT);
            }

            if (this.customTag.isEmpty()) {
                this.customTag = null;
            }
        });
        getOrEmpty(tag, CAN_PLACE_ON.TYPE).ifPresent(data -> this.canPlaceOnPredicates = List.copyOf(data.predicates));
        getOrEmpty(tag, CAN_BREAK).ifPresent(data -> this.canBreakPredicates = List.copyOf(data.predicates));
        Set<DataComponentType<?>> handledTags = getTopLevelHandledDcts((Class<? extends CraftMetaItem>)this.getClass());
        if (extraHandledTags != null) {
            extraHandledTags.addAll(handledTags);
            handledTags = extraHandledTags;
        }

        for (Entry<DataComponentType<?>, Optional<?>> key : tag.entrySet()) {
            if (!handledTags.contains(key.getKey())) {
                @SuppressWarnings("unchecked")
                DataComponentType<Object> type = (DataComponentType<Object>)key.getKey();
                key.getValue().ifPresent(value -> this.unhandledTags.set(type, value));
            }

            if (key.getValue().isEmpty()) {
                this.removedTags.add(key.getKey());
            }
        }
    }

    static CraftMetaItem.EnchantmentMap buildEnchantments(ItemEnchantments tag) {
        CraftMetaItem.EnchantmentMap enchantments = new CraftMetaItem.EnchantmentMap();
        tag.entrySet().forEach(entry -> {
            Holder<net.minecraft.world.item.enchantment.Enchantment> id = (Holder<net.minecraft.world.item.enchantment.Enchantment>)entry.getKey();
            int level = entry.getIntValue();
            Enchantment enchant = CraftEnchantment.minecraftHolderToBukkit(id);
            if (enchant != null) {
                enchantments.put(enchant, level);
            }
        });
        return enchantments;
    }

    static Multimap<Attribute, AttributeModifier> buildModifiers(ItemAttributeModifiers tag) {
        Multimap<Attribute, AttributeModifier> modifiers = LinkedHashMultimap.create();
        List<net.minecraft.world.item.component.ItemAttributeModifiers.Entry> mods = tag.modifiers();
        int size = mods.size();

        for (int i = 0; i < size; i++) {
            net.minecraft.world.item.component.ItemAttributeModifiers.Entry entry = mods.get(i);
            net.minecraft.world.entity.ai.attributes.AttributeModifier nmsModifier = entry.modifier();
            AttributeModifier attribMod = CraftAttributeInstance.convert(nmsModifier);
            Attribute attribute = CraftAttribute.minecraftHolderToBukkit(entry.attribute());
            if (attribute != null) {
                EquipmentSlotGroup slotName = entry.slot();
                org.bukkit.inventory.EquipmentSlotGroup slot = null;

                try {
                    slot = CraftEquipmentSlot.getSlotGroup(slotName);
                } catch (IllegalArgumentException var12) {
                }

                if (slot == null) {
                    modifiers.put(attribute, attribMod);
                } else {
                    attribMod = new AttributeModifier(attribMod.getKey(), attribMod.getAmount(), attribMod.getOperation(), slot);
                    modifiers.put(attribute, attribMod);
                }
            }
        }

        return modifiers;
    }

    CraftMetaItem(Map<String, Object> map) {
        this.displayName = CraftChatMessage.fromJSONOrString(SerializableMeta.getString(map, NAME.BUKKIT, true), true, false);
        this.itemName = CraftChatMessage.fromJSONOrNull(SerializableMeta.getString(map, ITEM_NAME.BUKKIT, true));
        Iterable<?> lore = (Iterable<?>)SerializableMeta.getObject(Iterable.class, map, LORE.BUKKIT, true);
        if (lore != null) {
            safelyAdd(lore, this.lore = new ArrayList<>(), true);
        }

        Object customModelData = SerializableMeta.getObject(Object.class, map, CUSTOM_MODEL_DATA.BUKKIT, true);
        if (customModelData instanceof CustomModelDataComponent component) {
            this.setCustomModelDataComponent(component);
        } else {
            this.setCustomModelData((Integer)customModelData);
        }

        Integer enchantmentValue = (Integer)SerializableMeta.getObject(Integer.class, map, ENCHANTABLE.BUKKIT, true);
        if (enchantmentValue != null) {
            this.setEnchantable(enchantmentValue);
        }

        Object blockData = SerializableMeta.getObject(Object.class, map, BLOCK_DATA.BUKKIT, true);
        if (blockData != null) {
            Map<String, String> mapBlockData = new HashMap<>();
            if (blockData instanceof Map<?, ?> blockDataMap) {
                for (Entry<?, ?> entry : blockDataMap.entrySet()) {
                    mapBlockData.put(entry.getKey().toString(), entry.getValue().toString());
                }
            } else {
                CompoundTag blockDataTag = (CompoundTag)CraftNBTTagConfigSerializer.deserialize(blockData);

                for (String key : blockDataTag.keySet()) {
                    mapBlockData.put(key, (String)blockDataTag.getString(key).orElseThrow());
                }
            }

            this.blockData = mapBlockData;
        }

        this.enchantments = buildEnchantments(map, ENCHANTMENTS);
        this.attributeModifiers = buildModifiers(map, ATTRIBUTES);
        Integer repairCost = (Integer)SerializableMeta.getObject(Integer.class, map, REPAIR.BUKKIT, true);
        if (repairCost != null) {
            this.setRepairCost(repairCost);
        }

        Iterable<?> hideFlags = (Iterable<?>)SerializableMeta.getObject(Iterable.class, map, HIDEFLAGS.BUKKIT, true);
        if (hideFlags != null) {
            for (Object hideFlagObject : hideFlags) {
                String hideFlagString = (String)hideFlagObject;

                try {
                    ItemFlag hideFlatEnum = CraftItemFlag.stringToBukkit(hideFlagString);
                    this.addItemFlags(hideFlatEnum);
                } catch (IllegalArgumentException var35) {
                }
            }
        }

        String tooltipStyle = SerializableMeta.getString(map, TOOLTIP_STYLE.BUKKIT, true);
        if (tooltipStyle != null) {
            this.setTooltipStyle(NamespacedKey.fromString(tooltipStyle));
        }

        String itemModel = SerializableMeta.getString(map, ITEM_MODEL.BUKKIT, true);
        if (itemModel != null) {
            this.setItemModel(NamespacedKey.fromString(itemModel));
        }

        Boolean unbreakable = (Boolean)SerializableMeta.getObject(Boolean.class, map, UNBREAKABLE.BUKKIT, true);
        if (unbreakable != null) {
            this.setUnbreakable(unbreakable);
        }

        Boolean enchantmentGlintOverride = (Boolean)SerializableMeta.getObject(Boolean.class, map, ENCHANTMENT_GLINT_OVERRIDE.BUKKIT, true);
        if (enchantmentGlintOverride != null) {
            this.setEnchantmentGlintOverride(enchantmentGlintOverride);
        }

        Boolean glider = (Boolean)SerializableMeta.getObject(Boolean.class, map, GLIDER.BUKKIT, true);
        if (glider != null) {
            this.setGlider(glider);
        }

        String damageResistant = SerializableMeta.getString(map, DAMAGE_RESISTANT.BUKKIT, true);
        if (damageResistant != null) {
            Tag<DamageType> tag = Bukkit.getTag("damage_types", NamespacedKey.fromString(damageResistant), DamageType.class);
            if (tag != null) {
                this.setDamageResistant(tag);
            }
        }

        Integer maxStackSize = (Integer)SerializableMeta.getObject(Integer.class, map, MAX_STACK_SIZE.BUKKIT, true);
        if (maxStackSize != null) {
            this.setMaxStackSize(maxStackSize);
        }

        String rarity = SerializableMeta.getString(map, RARITY.BUKKIT, true);
        if (rarity != null) {
            this.setRarity(ItemRarity.valueOf(rarity));
        }

        ItemStack remainder = (ItemStack)SerializableMeta.getObject(ItemStack.class, map, USE_REMAINDER.BUKKIT, true);
        if (remainder != null) {
            this.setUseRemainder(remainder);
        }

        CraftUseCooldownComponent cooldown = (CraftUseCooldownComponent)SerializableMeta.getObject(
            CraftUseCooldownComponent.class, map, USE_COOLDOWN.BUKKIT, true
        );
        if (cooldown != null) {
            this.setUseCooldown(cooldown);
        }

        CraftFoodComponent food = (CraftFoodComponent)SerializableMeta.getObject(CraftFoodComponent.class, map, FOOD.BUKKIT, true);
        if (food != null) {
            this.setFood(food);
        }

        CraftToolComponent tool = (CraftToolComponent)SerializableMeta.getObject(CraftToolComponent.class, map, TOOL.BUKKIT, true);
        if (tool != null) {
            this.setTool(tool);
        }

        CraftEquippableComponent equippable = (CraftEquippableComponent)SerializableMeta.getObject(CraftEquippableComponent.class, map, EQUIPPABLE.BUKKIT, true);
        if (equippable != null) {
            this.setEquippable(equippable);
        }

        CraftJukeboxComponent jukeboxPlayable = (CraftJukeboxComponent)SerializableMeta.getObject(
            CraftJukeboxComponent.class, map, JUKEBOX_PLAYABLE.BUKKIT, true
        );
        if (jukeboxPlayable != null) {
            this.setJukeboxPlayable(jukeboxPlayable);
        }

        Integer damage = (Integer)SerializableMeta.getObject(Integer.class, map, DAMAGE.BUKKIT, true);
        if (damage != null) {
            this.setDamage(damage);
        }

        Integer maxDamage = (Integer)SerializableMeta.getObject(Integer.class, map, MAX_DAMAGE.BUKKIT, true);
        if (maxDamage != null) {
            this.setMaxDamage(maxDamage);
        }

        String internal = SerializableMeta.getString(map, "internal", true);
        if (internal != null) {
            ByteArrayInputStream buf = new ByteArrayInputStream(Base64.getDecoder().decode(internal));

            try {
                CompoundTag internalTag = NbtIo.readCompressed(buf, NbtAccounter.unlimitedHeap());
                this.deserializeInternal(internalTag, map);
            } catch (IOException var34) {
                LOGGER.error("Failed to read internal tag from object", var34);
            }
        }

        String unhandled = SerializableMeta.getString(map, "unhandled", true);
        if (unhandled != null) {
            ByteArrayInputStream buf = new ByteArrayInputStream(Base64.getDecoder().decode(unhandled));

            try {
                CompoundTag unhandledTag = NbtIo.readCompressed(buf, NbtAccounter.unlimitedHeap());
                DataComponentPatch unhandledPatch = (DataComponentPatch)DataComponentPatch.CODEC
                    .parse(CraftRegistry.getMinecraftRegistry().createSerializationContext(NbtOps.INSTANCE), unhandledTag)
                    .result()
                    .get();
                getOrEmpty(unhandledPatch, CAN_PLACE_ON).ifPresent(data -> this.canPlaceOnPredicates = List.copyOf(data.predicates));
                getOrEmpty(unhandledPatch, CAN_BREAK).ifPresent(data -> this.canBreakPredicates = List.copyOf(data.predicates));
                this.unhandledTags.copy(unhandledPatch.forget(type -> type == CAN_PLACE_ON.TYPE || type == CAN_BREAK.TYPE));

                for (Entry<DataComponentType<?>, Optional<?>> entry : unhandledPatch.entrySet()) {
                    if (entry.getValue().isEmpty()) {
                        DataComponentType<?> key = entry.getKey();
                        this.unhandledTags.clear(key);
                        this.removedTags.add(key);
                    }
                }
            } catch (IOException var36) {
                LOGGER.error("Failed to read unhandled tag for item", var36);
            }
        }

        Iterable<?> removed = (Iterable<?>)SerializableMeta.getObject(Iterable.class, map, "removed", true);
        if (removed != null) {
            RegistryAccess registryAccess = CraftRegistry.getMinecraftRegistry();
            Registry<DataComponentType<?>> componentTypeRegistry = registryAccess.lookupOrThrow(Registries.DATA_COMPONENT_TYPE);

            for (Object removedObject : removed) {
                String removedString = (String)removedObject;
                DataComponentType<?> component = (DataComponentType<?>)componentTypeRegistry.getValue(Identifier.parse(removedString));
                if (component != null) {
                    this.removedTags.add(component);
                }
            }
        }

        Object nbtMap = SerializableMeta.getObject(Object.class, map, BUKKIT_CUSTOM_TAG.BUKKIT, true);
        if (nbtMap != null) {
            this.persistentDataContainer.putAll((CompoundTag)CraftNBTTagConfigSerializer.deserialize(nbtMap));
        }

        String custom = SerializableMeta.getString(map, "custom", true);
        if (custom != null) {
            ByteArrayInputStream buf = new ByteArrayInputStream(Base64.getDecoder().decode(custom));

            try {
                this.customTag = NbtIo.readCompressed(buf, NbtAccounter.unlimitedHeap());
            } catch (IOException var33) {
                LOGGER.error("Failed to read custom tag for item", var33);
            }
        }
    }

    void deserializeInternal(CompoundTag tag, Object context) {
        if (tag.getList(ATTRIBUTES.NBT).isPresent()) {
            this.attributeModifiers = buildModifiersLegacy(tag, ATTRIBUTES);
        }
    }

    private static Multimap<Attribute, AttributeModifier> buildModifiersLegacy(CompoundTag tag, CraftMetaItem.ItemMetaKey key) {
        Multimap<Attribute, AttributeModifier> modifiers = LinkedHashMultimap.create();
        ListTag mods = tag.getListOrEmpty(key.NBT);
        int i = 0;

        for (int size = mods.size(); i < size; i++) {
            CompoundTag entry = mods.getCompoundOrEmpty(i);
            if (!entry.isEmpty()) {
                net.minecraft.world.entity.ai.attributes.AttributeModifier nmsModifier = (net.minecraft.world.entity.ai.attributes.AttributeModifier)net.minecraft.world.entity.ai.attributes.AttributeModifier.CODEC
                    .parse(NbtOps.INSTANCE, entry)
                    .resultOrPartial()
                    .orElse(null);
                if (nmsModifier != null) {
                    AttributeModifier attribMod = CraftAttributeInstance.convert(nmsModifier);
                    String attributeName = entry.getString(ATTRIBUTES_IDENTIFIER.NBT).<String>map(CraftAttributeMap::convertIfNeeded).orElse(null);
                    if (attributeName != null && !attributeName.isEmpty()) {
                        Attribute attribute = CraftAttribute.stringToBukkit(attributeName);
                        if (attribute != null) {
                            Optional<String> attributeSlot = entry.getString(ATTRIBUTES_SLOT.NBT);
                            if (attributeSlot.isPresent()) {
                                String slotName = attributeSlot.get();
                                if (slotName.isEmpty()) {
                                    modifiers.put(attribute, attribMod);
                                    continue;
                                }

                                EquipmentSlot slot = null;

                                try {
                                    slot = CraftEquipmentSlot.getSlot(net.minecraft.world.entity.EquipmentSlot.byName(slotName.toLowerCase(Locale.ROOT)));
                                } catch (IllegalArgumentException var15) {
                                }

                                if (slot == null) {
                                    modifiers.put(attribute, attribMod);
                                    continue;
                                }

                                attribMod = new AttributeModifier(attribMod.getKey(), attribMod.getAmount(), attribMod.getOperation(), slot.getGroup());
                            }

                            modifiers.put(attribute, attribMod);
                        }
                    }
                }
            }
        }

        return modifiers;
    }

    static CraftMetaItem.EnchantmentMap buildEnchantments(Map<String, Object> map, CraftMetaItem.ItemMetaKey key) {
        Map<?, ?> ench = (Map<?, ?>)SerializableMeta.getObject(Map.class, map, key.BUKKIT, true);
        if (ench == null) {
            return null;
        } else {
            CraftMetaItem.EnchantmentMap enchantments = new CraftMetaItem.EnchantmentMap();

            for (Entry<?, ?> entry : ench.entrySet()) {
                Enchantment enchantment = CraftEnchantment.stringToBukkit(entry.getKey().toString());
                if (enchantment != null && entry.getValue() instanceof Integer) {
                    enchantments.put(enchantment, (Integer)entry.getValue());
                }
            }

            return enchantments;
        }
    }

    static Multimap<Attribute, AttributeModifier> buildModifiers(Map<String, Object> map, CraftMetaItem.ItemMetaKey key) {
        Map<?, ?> mods = (Map<?, ?>)SerializableMeta.getObject(Map.class, map, key.BUKKIT, true);
        Multimap<Attribute, AttributeModifier> result = LinkedHashMultimap.create();
        if (mods == null) {
            return null;
        } else {
            for (Object obj : mods.keySet()) {
                if (obj instanceof String attributeName && !Strings.isNullOrEmpty(attributeName)) {
                    List<?> list = (List<?>)SerializableMeta.getObject(List.class, mods, attributeName, true);
                    if (list == null || list.isEmpty()) {
                        return result;
                    }

                    for (Object o : list) {
                        if (o instanceof AttributeModifier modifier) {
                            Attribute attribute = CraftAttribute.stringToBukkit(attributeName);
                            if (attribute != null) {
                                result.put(attribute, modifier);
                            }
                        }
                    }
                }
            }

            return result;
        }
    }

    @Overridden
    void applyToItem(CraftMetaItem.Applicator tag) {
        if (this.hasDisplayName()) {
            tag.put(NAME, this.displayName);
        }

        if (this.hasItemName()) {
            tag.put(ITEM_NAME, this.itemName);
        }

        if (this.lore != null) {
            tag.put(LORE, new ItemLore(this.lore));
        }

        if (this.hasCustomModelDataComponent()) {
            tag.put(CUSTOM_MODEL_DATA, this.customModelData.getHandle());
        }

        if (this.hasEnchantable()) {
            tag.put(ENCHANTABLE, new Enchantable(this.enchantableValue));
        }

        if (this.hasBlockData()) {
            tag.put(BLOCK_DATA, new BlockItemStateProperties(this.blockData));
        }

        this.applyEnchantments(this.enchantments, tag, ENCHANTMENTS);
        this.applyModifiers(this.attributeModifiers, tag);
        if (this.hasRepairCost()) {
            tag.put(REPAIR, this.repairCost);
        }

        if (this.tooltipDisplay != null) {
            tag.put(
                TOOLTIP_DISPLAY, new TooltipDisplay(this.tooltipDisplay.hideTooltip(), new ReferenceLinkedOpenHashSet(this.tooltipDisplay.hiddenComponents()))
            );
        }

        if (this.hasTooltipStyle()) {
            tag.put(TOOLTIP_STYLE, CraftNamespacedKey.toMinecraft(this.getTooltipStyle()));
        }

        if (this.hasItemModel()) {
            tag.put(ITEM_MODEL, CraftNamespacedKey.toMinecraft(this.getItemModel()));
        }

        if (this.isUnbreakable()) {
            tag.put(UNBREAKABLE, Unit.INSTANCE);
        }

        if (this.hasEnchantmentGlintOverride()) {
            tag.put(ENCHANTMENT_GLINT_OVERRIDE, this.getEnchantmentGlintOverride());
        }

        if (this.isGlider()) {
            tag.put(GLIDER, Unit.INSTANCE);
        }

        if (this.hasDamageResistant()) {
            tag.put(DAMAGE_RESISTANT, new DamageResistant(this.damageResistant));
        }

        if (this.hasMaxStackSize()) {
            tag.put(MAX_STACK_SIZE, this.maxStackSize);
        }

        if (this.hasRarity()) {
            tag.put(RARITY, Rarity.valueOf(this.rarity.name()));
        }

        if (this.hasUseRemainder()) {
            tag.put(USE_REMAINDER, new UseRemainder(CraftItemStack.asNMSCopy(this.useRemainder)));
        }

        if (this.hasUseCooldown()) {
            tag.put(USE_COOLDOWN, this.useCooldown.getHandle());
        }

        if (this.hasFood()) {
            tag.put(FOOD, this.food.getHandle());
        }

        if (this.hasTool()) {
            tag.put(TOOL, this.tool.getHandle());
        }

        if (this.hasEquippable()) {
            tag.put(EQUIPPABLE, this.equippable.getHandle());
        }

        if (this.hasJukeboxPlayable()) {
            tag.put(JUKEBOX_PLAYABLE, this.jukebox.getHandle());
        }

        if (this.hasDamageValue()) {
            tag.put(DAMAGE, this.damage);
        }

        if (this.hasMaxDamage()) {
            tag.put(MAX_DAMAGE, this.maxDamage);
        }

        if (this.canPlaceOnPredicates != null && !this.canPlaceOnPredicates.isEmpty()) {
            tag.put(CAN_PLACE_ON, new AdventureModePredicate(this.canPlaceOnPredicates));
        }

        if (this.canBreakPredicates != null && !this.canBreakPredicates.isEmpty()) {
            tag.put(CAN_BREAK, new AdventureModePredicate(this.canBreakPredicates));
        }

        for (Entry<DataComponentType<?>, Optional<?>> e : this.unhandledTags.build().entrySet()) {
            @SuppressWarnings("unchecked")
            DataComponentType<Object> type = (DataComponentType<Object>)e.getKey();
            e.getValue().ifPresent(value -> tag.builder.set(type, value));
        }

        for (DataComponentType<?> removed : this.removedTags) {
            if (!tag.builder.isSet(removed)) {
                tag.builder.remove(removed);
            }
        }

        CompoundTag customTag = this.customTag != null ? this.customTag.copy() : null;
        if (!this.persistentDataContainer.isEmpty()) {
            CompoundTag pdcTag = new CompoundTag();
            Map<String, net.minecraft.nbt.Tag> rawPublicMap = this.persistentDataContainer.getRaw();

            for (Entry<String, net.minecraft.nbt.Tag> entry : rawPublicMap.entrySet()) {
                pdcTag.put(entry.getKey(), entry.getValue());
            }

            if (customTag == null) {
                customTag = new CompoundTag();
            }

            customTag.put(BUKKIT_CUSTOM_TAG.BUKKIT, pdcTag);
        }

        if (customTag != null) {
            tag.put(CUSTOM_DATA, CustomData.of(customTag));
        }
    }

    void applyEnchantments(Map<Enchantment, Integer> enchantments, CraftMetaItem.Applicator tag, CraftMetaItem.ItemMetaKeyType<ItemEnchantments> key) {
        if (enchantments != null) {
            Mutable list = new Mutable(ItemEnchantments.EMPTY);

            for (Entry<Enchantment, Integer> entry : enchantments.entrySet()) {
                list.set(CraftEnchantment.bukkitToMinecraftHolder(entry.getKey()), entry.getValue());
            }

            tag.put(key, list.toImmutable());
        }
    }

    void applyModifiers(Multimap<Attribute, AttributeModifier> modifiers, CraftMetaItem.Applicator tag) {
        if (modifiers != null) {
            net.minecraft.world.item.component.ItemAttributeModifiers.Builder list = ItemAttributeModifiers.builder();

            for (Entry<Attribute, AttributeModifier> entry : modifiers.entries()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    net.minecraft.world.entity.ai.attributes.AttributeModifier nmsModifier = CraftAttributeInstance.convert(entry.getValue());
                    Holder<net.minecraft.world.entity.ai.attributes.Attribute> name = CraftAttribute.bukkitToMinecraftHolder(entry.getKey());
                    if (name != null) {
                        EquipmentSlotGroup group = CraftEquipmentSlot.getNMSGroup(entry.getValue().getSlotGroup());
                        list.add(name, nmsModifier, group);
                    }
                }
            }

            tag.put(ATTRIBUTES, list.build());
        }
    }

    boolean applicableTo(Material type) {
        if (type != Material.AIR && type.isItem()) {
            return this.getClass() == CraftMetaItem.class ? true : type.asItemType().getItemMetaClass() == this.getClass().getInterfaces()[0];
        } else {
            return false;
        }
    }

    @Overridden
    boolean isEmpty() {
        return !this.hasDisplayName()
            && !this.hasItemName()
            && !this.hasLocalizedName()
            && !this.hasEnchants()
            && this.lore == null
            && !this.hasCustomModelDataComponent()
            && !this.hasEnchantable()
            && !this.hasBlockData()
            && !this.hasRepairCost()
            && this.unhandledTags.build().isEmpty()
            && this.removedTags.isEmpty()
            && this.persistentDataContainer.isEmpty()
            && !this.hasAnyItemFlag()
            && !this.isHideTooltip()
            && !this.hasTooltipStyle()
            && !this.hasItemModel()
            && !this.isUnbreakable()
            && !this.hasEnchantmentGlintOverride()
            && !this.isGlider()
            && !this.hasDamageResistant()
            && !this.hasMaxStackSize()
            && !this.hasRarity()
            && !this.hasUseRemainder()
            && !this.hasUseCooldown()
            && !this.hasFood()
            && !this.hasTool()
            && !this.hasJukeboxPlayable()
            && !this.hasEquippable()
            && !this.hasDamageValue()
            && !this.hasMaxDamage()
            && !this.hasAttributeModifiers()
            && this.customTag == null
            && this.canPlaceOnPredicates == null
            && this.canBreakPredicates == null;
    }

    public Component customName() {
        return this.displayName == null ? null : PaperAdventure.asAdventure(this.displayName);
    }

    public void customName(Component customName) {
        this.displayName = customName == null ? null : PaperAdventure.asVanilla(customName);
    }

    public String getDisplayName() {
        return CraftChatMessage.fromComponent(this.displayName);
    }

    public BaseComponent[] getDisplayNameComponent() {
        return this.displayName == null ? new BaseComponent[0] : CraftChatMessage.vanillaToBungee(this.displayName);
    }

    public final void setDisplayName(String name) {
        this.displayName = CraftChatMessage.fromStringOrNull(name);
    }

    public void setDisplayNameComponent(BaseComponent[] component) {
        this.displayName = CraftChatMessage.bungeeToVanilla(component);
    }

    public boolean hasCustomName() {
        return this.displayName != null;
    }

    public String getItemName() {
        return CraftChatMessage.fromComponent(this.itemName);
    }

    public final void setItemName(String name) {
        this.itemName = CraftChatMessage.fromStringOrNull(name);
    }

    public boolean hasItemName() {
        return this.itemName != null;
    }

    public Component itemName() {
        return PaperAdventure.asAdventure(this.itemName);
    }

    public void itemName(Component name) {
        this.itemName = PaperAdventure.asVanilla(name);
    }

    public String getLocalizedName() {
        return this.getDisplayName();
    }

    public void setLocalizedName(String name) {
    }

    public boolean hasLocalizedName() {
        return false;
    }

    public boolean hasLore() {
        return this.lore != null && !this.lore.isEmpty();
    }

    public List<Component> lore() {
        return this.lore != null ? PaperAdventure.asAdventure(this.lore) : null;
    }

    public void lore(List<? extends Component> lore) {
        if (lore == null) {
            this.lore = null;
        } else {
            Preconditions.checkArgument(lore.size() <= 256, "lore cannot have more than %s lines", 256);

            for (int i = 0; i < lore.size(); i++) {
                Preconditions.checkArgument(lore.get(i) != null, "lore contains null entry at index: %s", i);
            }

            this.lore = PaperAdventure.asVanilla(lore);
        }
    }

    public boolean hasRepairCost() {
        return this.repairCost > 0;
    }

    public boolean hasEnchant(Enchantment enchant) {
        Preconditions.checkArgument(enchant != null, "Enchantment cannot be null");
        return this.hasEnchants() && this.enchantments.containsKey(enchant);
    }

    public int getEnchantLevel(Enchantment enchant) {
        Preconditions.checkArgument(enchant != null, "Enchantment cannot be null");
        Integer level = this.hasEnchants() ? this.enchantments.get(enchant) : null;
        return level == null ? 0 : level;
    }

    public Map<Enchantment, Integer> getEnchants() {
        return (Map<Enchantment, Integer>)(this.hasEnchants() ? ImmutableSortedMap.copyOfSorted(this.enchantments) : ImmutableMap.of());
    }

    public boolean addEnchant(Enchantment enchant, int level, boolean ignoreRestrictions) {
        Preconditions.checkArgument(enchant != null, "Enchantment cannot be null");
        if (this.enchantments == null) {
            this.enchantments = new CraftMetaItem.EnchantmentMap();
        }

        if (ignoreRestrictions
            || UlyxConfig.isDeveloperAllowInvalidEnchantLevels() && "minecraft".equals(enchant.getKey().getNamespace())
            || level >= enchant.getStartLevel() && level <= enchant.getMaxLevel()) {
            Integer old = this.enchantments.put(enchant, level);
            return old == null || old != level;
        } else {
            return false;
        }
    }

    public boolean removeEnchant(Enchantment enchant) {
        Preconditions.checkArgument(enchant != null, "Enchantment cannot be null");
        boolean enchantmentRemoved = this.hasEnchants() && this.enchantments.remove(enchant) != null;
        if (enchantmentRemoved && this.enchantments.isEmpty()) {
            this.enchantments = null;
        }

        return enchantmentRemoved;
    }

    public void removeEnchantments() {
        if (this.hasEnchants()) {
            this.enchantments = null;
        }
    }

    public boolean hasEnchants() {
        return this.enchantments != null && !this.enchantments.isEmpty();
    }

    public boolean hasConflictingEnchant(Enchantment enchant) {
        return checkConflictingEnchants(this.enchantments, enchant);
    }

    public void addItemFlags(ItemFlag... hideFlags) {
        if (this.tooltipDisplay == null) {
            this.tooltipDisplay = new TooltipDisplay(false, new ReferenceLinkedOpenHashSet());
        }

        for (ItemFlag f : hideFlags) {
            this.tooltipDisplay.hiddenComponents().addAll(ITEM_FLAG_EQUIVALENTS.get(f));
        }
    }

    public void removeItemFlags(ItemFlag... hideFlags) {
        if (this.tooltipDisplay != null) {
            for (ItemFlag f : hideFlags) {
                Set<DataComponentType<?>> dataComponentTypes = ITEM_FLAG_EQUIVALENTS.get(f);
                if (this.tooltipDisplay.hiddenComponents().containsAll(dataComponentTypes)) {
                    this.tooltipDisplay.hiddenComponents().removeAll(dataComponentTypes);
                }
            }
        }
    }

    public Set<ItemFlag> getItemFlags() {
        Set<ItemFlag> currentFlags = EnumSet.noneOf(ItemFlag.class);

        for (ItemFlag f : ItemFlag.values()) {
            if (this.hasItemFlag(f)) {
                currentFlags.add(f);
            }
        }

        return currentFlags;
    }

    public boolean hasItemFlag(ItemFlag flag) {
        return this.tooltipDisplay == null ? false : this.tooltipDisplay.hiddenComponents().containsAll(ITEM_FLAG_EQUIVALENTS.get(flag));
    }

    private boolean hasAnyItemFlag() {
        return this.tooltipDisplay != null && !this.tooltipDisplay.hiddenComponents().isEmpty();
    }

    public List<String> getLore() {
        return this.lore == null ? null : new ArrayList<>(Lists.transform(this.lore, CraftChatMessage::fromComponent));
    }

    public List<BaseComponent[]> getLoreComponents() {
        return this.lore == null ? null : new ArrayList<>(Lists.transform(this.lore, CraftChatMessage::vanillaToBungee));
    }

    public void setLore(List<String> lore) {
        Preconditions.checkArgument(lore == null || lore.size() <= 256, "lore cannot have more than %s lines", 256);
        if (lore != null && !lore.isEmpty()) {
            if (this.lore == null) {
                this.lore = new ArrayList<>(lore.size());
            } else {
                this.lore.clear();
            }

            safelyAdd(lore, this.lore, false);
        } else {
            this.lore = null;
        }
    }

    public void setLoreComponents(List<BaseComponent[]> lore) {
        Preconditions.checkArgument(lore == null || lore.size() <= 256, "lore cannot have more than %s lines", 256);
        if (lore == null) {
            this.lore = null;
        } else if (this.lore == null) {
            safelyAdd(lore, this.lore = new ArrayList<>(lore.size()), false);
        } else {
            this.lore.clear();
            safelyAdd(lore, this.lore, false);
        }
    }

    public boolean hasCustomModelData() {
        if (this.customModelData != null) {
            List<Float> floats = this.customModelData.getFloats();
            return !floats.isEmpty();
        } else {
            return false;
        }
    }

    public int getCustomModelData() {
        Preconditions.checkState(this.hasCustomModelData(), "We don't have CustomModelData! Check hasCustomModelData first!");
        return ((Float)this.customModelData.getFloats().get(0)).intValue();
    }

    public boolean hasCustomModelDataComponent() {
        return this.customModelData != null;
    }

    public CustomModelDataComponent getCustomModelDataComponent() {
        return this.hasCustomModelDataComponent()
            ? new CraftCustomModelDataComponent(this.customModelData)
            : new CraftCustomModelDataComponent(new CustomModelData(List.of(), List.of(), List.of(), List.of()));
    }

    public void setCustomModelData(Integer data) {
        this.customModelData = data == null
            ? null
            : new CraftCustomModelDataComponent(new CustomModelData(List.of(data.floatValue()), List.of(), List.of(), List.of()));
    }

    public void setCustomModelDataComponent(CustomModelDataComponent customModelData) {
        this.customModelData = customModelData == null ? null : new CraftCustomModelDataComponent((CraftCustomModelDataComponent)customModelData);
    }

    public boolean hasEnchantable() {
        return this.enchantableValue != null;
    }

    public int getEnchantable() {
        Preconditions.checkState(this.hasEnchantable(), "We don't have Enchantable! Check hasEnchantable first!");
        return this.enchantableValue;
    }

    public void setEnchantable(Integer data) {
        Preconditions.checkArgument(data == null || data > 0, "Enchantability must be positive");
        this.enchantableValue = data;
    }

    public boolean hasBlockData() {
        return this.blockData != null;
    }

    public BlockData getBlockData(Material material) {
        BlockState defaultData = CraftBlockType.bukkitToMinecraft(material).defaultBlockState();
        return CraftBlockData.fromData(this.hasBlockData() ? new BlockItemStateProperties(this.blockData).apply(defaultData) : defaultData);
    }

    public void setBlockData(BlockData blockData) {
        this.blockData = blockData == null ? null : ((CraftBlockData)blockData).toStates(true);
    }

    public int getRepairCost() {
        return this.repairCost;
    }

    public void setRepairCost(int cost) {
        this.repairCost = cost;
    }

    public boolean isHideTooltip() {
        return this.tooltipDisplay != null && this.tooltipDisplay.hideTooltip();
    }

    public void setHideTooltip(boolean hideTooltip) {
        if (this.tooltipDisplay == null) {
            this.tooltipDisplay = new TooltipDisplay(hideTooltip, new ReferenceLinkedOpenHashSet());
        } else {
            this.tooltipDisplay = new TooltipDisplay(hideTooltip, this.tooltipDisplay.hiddenComponents());
        }
    }

    public boolean hasTooltipStyle() {
        return this.tooltipStyle != null;
    }

    public NamespacedKey getTooltipStyle() {
        return this.tooltipStyle;
    }

    public void setTooltipStyle(NamespacedKey tooltipStyle) {
        this.tooltipStyle = tooltipStyle;
    }

    public boolean hasItemModel() {
        return this.itemModel != null;
    }

    public NamespacedKey getItemModel() {
        return this.itemModel;
    }

    public void setItemModel(NamespacedKey itemModel) {
        this.itemModel = itemModel;
    }

    public boolean isUnbreakable() {
        return this.unbreakable;
    }

    public void setUnbreakable(boolean unbreakable) {
        this.unbreakable = unbreakable;
    }

    public boolean hasEnchantmentGlintOverride() {
        return this.enchantmentGlintOverride != null;
    }

    public Boolean getEnchantmentGlintOverride() {
        Preconditions.checkState(this.hasEnchantmentGlintOverride(), "We don't have enchantment_glint_override! Check hasEnchantmentGlintOverride first!");
        return this.enchantmentGlintOverride;
    }

    public void setEnchantmentGlintOverride(Boolean override) {
        this.enchantmentGlintOverride = override;
    }

    public boolean isGlider() {
        return this.glider;
    }

    public void setGlider(boolean glider) {
        this.glider = glider;
    }

    public boolean isFireResistant() {
        return this.hasDamageResistant() && this.damageResistant == DamageTypeTags.IS_FIRE;
    }

    public void setFireResistant(boolean fireResistant) {
        this.damageResistant = DamageTypeTags.IS_FIRE;
    }

    public boolean hasDamageResistant() {
        return this.damageResistant != null;
    }

    public Tag<DamageType> getDamageResistant() {
        return this.hasDamageResistant()
            ? Bukkit.getTag("damage_types", CraftNamespacedKey.fromMinecraft(this.damageResistant.location()), DamageType.class)
            : null;
    }

    public void setDamageResistant(Tag<DamageType> tag) {
        this.damageResistant = tag != null ? ((CraftDamageTag)tag).getHandle().key() : null;
    }

    public boolean hasMaxStackSize() {
        return this.maxStackSize != null;
    }

    public int getMaxStackSize() {
        Preconditions.checkState(this.hasMaxStackSize(), "We don't have max_stack_size! Check hasMaxStackSize first!");
        return this.maxStackSize;
    }

    public void setMaxStackSize(Integer max) {
        Preconditions.checkArgument(max == null || max > 0, "max_stack_size must be > 0");
        Preconditions.checkArgument(max == null || max <= 99, "max_stack_size must be <= 99");
        this.maxStackSize = max;
    }

    public boolean hasRarity() {
        return this.rarity != null;
    }

    public ItemRarity getRarity() {
        Preconditions.checkState(this.hasRarity(), "We don't have rarity! Check hasRarity first!");
        return this.rarity;
    }

    public void setRarity(ItemRarity rarity) {
        this.rarity = rarity;
    }

    public boolean hasUseRemainder() {
        return this.useRemainder != null;
    }

    public ItemStack getUseRemainder() {
        return this.useRemainder;
    }

    public void setUseRemainder(ItemStack useRemainder) {
        Preconditions.checkArgument(useRemainder == null || !useRemainder.isEmpty(), "Item cannot be empty");
        this.useRemainder = useRemainder;
    }

    public boolean hasUseCooldown() {
        return this.useCooldown != null;
    }

    public UseCooldownComponent getUseCooldown() {
        return this.hasUseCooldown() ? new CraftUseCooldownComponent(this.useCooldown) : new CraftUseCooldownComponent(new UseCooldown(1.0F));
    }

    public void setUseCooldown(UseCooldownComponent cooldown) {
        this.useCooldown = cooldown == null ? null : new CraftUseCooldownComponent((CraftUseCooldownComponent)cooldown);
    }

    public boolean hasFood() {
        return this.food != null;
    }

    public FoodComponent getFood() {
        return this.hasFood() ? new CraftFoodComponent(this.food) : new CraftFoodComponent(new FoodProperties(0, 0.0F, false));
    }

    public void setFood(FoodComponent food) {
        this.food = food == null ? null : new CraftFoodComponent((CraftFoodComponent)food);
    }

    public boolean hasTool() {
        return this.tool != null;
    }

    public ToolComponent getTool() {
        return this.hasTool() ? new CraftToolComponent(this.tool) : new CraftToolComponent(new Tool(Collections.emptyList(), 1.0F, 0, true));
    }

    public void setTool(ToolComponent tool) {
        this.tool = tool == null ? null : new CraftToolComponent((CraftToolComponent)tool);
    }

    public boolean hasEquippable() {
        return this.equippable != null;
    }

    public EquippableComponent getEquippable() {
        return this.hasEquippable()
            ? new CraftEquippableComponent(this.equippable)
            : new CraftEquippableComponent(Equippable.builder(net.minecraft.world.entity.EquipmentSlot.HEAD).build());
    }

    public void setEquippable(EquippableComponent equippable) {
        this.equippable = equippable == null ? null : new CraftEquippableComponent((CraftEquippableComponent)equippable);
    }

    public boolean hasJukeboxPlayable() {
        return this.jukebox != null;
    }

    public JukeboxPlayableComponent getJukeboxPlayable() {
        return this.hasJukeboxPlayable()
            ? new CraftJukeboxComponent(this.jukebox)
            : new CraftJukeboxComponent(new JukeboxPlayable(new EitherHolder(JukeboxSongs.THIRTEEN)));
    }

    public void setJukeboxPlayable(JukeboxPlayableComponent jukeboxPlayable) {
        this.jukebox = jukeboxPlayable == null ? null : new CraftJukeboxComponent((CraftJukeboxComponent)jukeboxPlayable);
    }

    public boolean hasAttributeModifiers() {
        return this.attributeModifiers != null && !this.attributeModifiers.isEmpty();
    }

    public Multimap<Attribute, AttributeModifier> getAttributeModifiers() {
        return this.hasAttributeModifiers() ? ImmutableMultimap.copyOf(this.attributeModifiers) : null;
    }

    private void checkAttributeList() {
        if (this.attributeModifiers == null) {
            this.attributeModifiers = LinkedHashMultimap.create();
        }
    }

    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(@Nullable EquipmentSlot slot) {
        if (this.attributeModifiers == null) {
            return LinkedHashMultimap.create();
        } else {
            SetMultimap<Attribute, AttributeModifier> result = LinkedHashMultimap.create();

            for (Entry<Attribute, AttributeModifier> entry : this.attributeModifiers.entries()) {
                if (entry.getValue().getSlotGroup().test(slot)) {
                    result.put(entry.getKey(), entry.getValue());
                }
            }

            return result;
        }
    }

    public Collection<AttributeModifier> getAttributeModifiers(@Nonnull Attribute attribute) {
        Preconditions.checkArgument(attribute != null, "Attribute cannot be null");
        if (this.attributeModifiers == null) {
            return null;
        } else {
            return this.attributeModifiers.containsKey(attribute) ? ImmutableList.copyOf(this.attributeModifiers.get(attribute)) : null;
        }
    }

    public boolean addAttributeModifier(@Nonnull Attribute attribute, @Nonnull AttributeModifier modifier) {
        Preconditions.checkArgument(attribute != null, "Attribute cannot be null");
        Preconditions.checkArgument(modifier != null, "AttributeModifier cannot be null");
        if (this.attributeModifiers != null) {
            for (Entry<Attribute, AttributeModifier> entry : this.attributeModifiers.entries()) {
                Preconditions.checkArgument(
                    !entry.getValue().getKey().equals(modifier.getKey()) || entry.getKey() != attribute,
                    "Cannot register AttributeModifier. Modifier is already applied! %s",
                    modifier
                );
            }
        }

        this.checkAttributeList();
        return this.attributeModifiers.put(attribute, modifier);
    }

    public void setAttributeModifiers(@Nullable Multimap<Attribute, AttributeModifier> attributeModifiers) {
        if (attributeModifiers == null) {
            this.attributeModifiers = null;
        } else if (attributeModifiers.isEmpty()) {
            this.attributeModifiers = LinkedHashMultimap.create();
        } else {
            if (this.attributeModifiers != null) {
                this.attributeModifiers.clear();
            }

            Iterator<Entry<Attribute, AttributeModifier>> iterator = attributeModifiers.entries().iterator();

            while (iterator.hasNext()) {
                Entry<Attribute, AttributeModifier> next = iterator.next();
                if (next.getKey() != null && next.getValue() != null) {
                    this.checkAttributeList();
                    this.attributeModifiers.put(next.getKey(), next.getValue());
                } else {
                    iterator.remove();
                }
            }
        }
    }

    public boolean removeAttributeModifier(@Nonnull Attribute attribute) {
        Preconditions.checkArgument(attribute != null, "Attribute cannot be null");
        return this.attributeModifiers == null ? false : !this.attributeModifiers.removeAll(attribute).isEmpty();
    }

    public boolean removeAttributeModifier(@Nonnull EquipmentSlot slot) {
        if (this.attributeModifiers == null) {
            return false;
        } else {
            int removed = 0;
            Iterator<Entry<Attribute, AttributeModifier>> iter = this.attributeModifiers.entries().iterator();

            while (iter.hasNext()) {
                Entry<Attribute, AttributeModifier> entry = iter.next();
                if (entry.getValue().getSlotGroup().test(slot)) {
                    iter.remove();
                    removed++;
                }
            }

            return removed > 0;
        }
    }

    public boolean removeAttributeModifier(@Nonnull Attribute attribute, @Nonnull AttributeModifier modifier) {
        Preconditions.checkArgument(attribute != null, "Attribute cannot be null");
        Preconditions.checkArgument(modifier != null, "AttributeModifier cannot be null");
        if (this.attributeModifiers == null) {
            return false;
        } else {
            int removed = 0;
            Iterator<Entry<Attribute, AttributeModifier>> iter = this.attributeModifiers.entries().iterator();

            while (iter.hasNext()) {
                Entry<Attribute, AttributeModifier> entry = iter.next();
                if (entry.getKey() != null && entry.getValue() != null) {
                    if (entry.getKey() == attribute && entry.getValue().getKey().equals(modifier.getKey())) {
                        iter.remove();
                        removed++;
                    }
                } else {
                    iter.remove();
                    removed++;
                }
            }

            return removed > 0;
        }
    }

    public String getAsString() {
        CraftMetaItem.Applicator tag = new CraftMetaItem.Applicator() {};
        this.applyToItem(tag);
        DataComponentPatch patch = tag.build();
        net.minecraft.nbt.Tag nbt = (net.minecraft.nbt.Tag)DataComponentPatch.CODEC
            .encodeStart(CraftRegistry.getMinecraftRegistry().createSerializationContext(NbtOps.INSTANCE), patch)
            .getOrThrow();
        return nbt.toString();
    }

    public String getAsComponentString() {
        CraftMetaItem.Applicator tag = new CraftMetaItem.Applicator() {};
        this.applyToItem(tag);
        DataComponentPatch patch = tag.build();
        RegistryAccess registryAccess = CraftRegistry.getMinecraftRegistry();
        DynamicOps<net.minecraft.nbt.Tag> ops = registryAccess.createSerializationContext(NbtOps.INSTANCE);
        Registry<DataComponentType<?>> componentTypeRegistry = registryAccess.lookupOrThrow(Registries.DATA_COMPONENT_TYPE);
        StringJoiner componentString = new StringJoiner(",", "[", "]");

        for (Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
            DataComponentType<?> componentType = entry.getKey();
            Optional<?> componentValue = entry.getValue();
            String componentKey = ((ResourceKey)componentTypeRegistry.getResourceKey(componentType).orElseThrow()).identifier().toString();
            if (componentValue.isPresent()) {
                @SuppressWarnings("unchecked")
                DataComponentType<Object> type = (DataComponentType<Object>)componentType;
                net.minecraft.nbt.Tag componentValueAsNBT = type.codecOrThrow()
                    .encodeStart(ops, componentValue.get())
                    .getOrThrow();
                String componentValueAsNBTString = new SnbtPrinterTagVisitor("", 0, new ArrayList()).visit(componentValueAsNBT);
                componentString.add(componentKey + "=" + componentValueAsNBTString);
            } else {
                componentString.add("!" + componentKey);
            }
        }

        return componentString.toString();
    }

    public CustomItemTagContainer getCustomTagContainer() {
        return new DeprecatedCustomTagContainer(this.getPersistentDataContainer());
    }

    public PersistentDataContainer getPersistentDataContainer() {
        return this.persistentDataContainer;
    }

    private static boolean compareModifiers(Multimap<Attribute, AttributeModifier> first, Multimap<Attribute, AttributeModifier> second) {
        if (first != null && second != null) {
            if (first.isEmpty() && second.isEmpty()) {
                return true;
            } else {
                for (Entry<Attribute, AttributeModifier> entry : first.entries()) {
                    if (!second.containsEntry(entry.getKey(), entry.getValue())) {
                        return false;
                    }
                }

                for (Entry<Attribute, AttributeModifier> entryx : second.entries()) {
                    if (!first.containsEntry(entryx.getKey(), entryx.getValue())) {
                        return false;
                    }
                }

                return true;
            }
        } else {
            return false;
        }
    }

    public boolean hasDamage() {
        return this.damage != null && this.damage > 0;
    }

    public int getDamage() {
        return this.damage == null ? 0 : this.damage;
    }

    public void setDamage(int damage) {
        Preconditions.checkArgument(damage >= 0, "Damage cannot be negative");
        Preconditions.checkArgument(!this.hasMaxDamage() || damage <= this.maxDamage, "Damage cannot exceed max damage");
        this.damage = damage;
    }

    public boolean hasDamageValue() {
        return this.damage != null;
    }

    public void resetDamage() {
        this.damage = null;
    }

    public boolean hasMaxDamage() {
        return this.maxDamage != null;
    }

    public int getMaxDamage() {
        Preconditions.checkState(this.hasMaxDamage(), "We don't have max_damage! Check hasMaxDamage first!");
        return this.maxDamage;
    }

    public void setMaxDamage(Integer maxDamage) {
        Preconditions.checkArgument(maxDamage == null || maxDamage > 0, "Max damage should be positive");
        this.maxDamage = maxDamage;
    }

    @Override
    public final boolean equals(Object object) {
        if (object == null) {
            return false;
        } else if (object == this) {
            return true;
        } else {
            return !(object instanceof CraftMetaItem) ? false : CraftItemFactory.instance().equals(this, (ItemMeta)object);
        }
    }

    @Overridden
    boolean equalsCommon(CraftMetaItem meta) {
        return (this.hasDisplayName() ? meta.hasDisplayName() && this.displayName.equals(meta.displayName) : !meta.hasDisplayName())
            && (this.hasItemName() ? meta.hasItemName() && this.itemName.equals(meta.itemName) : !meta.hasItemName())
            && (this.hasEnchants() ? meta.hasEnchants() && this.enchantments.equals(meta.enchantments) : !meta.hasEnchants())
            && Objects.equals(this.lore, meta.lore)
            && (
                this.hasCustomModelDataComponent()
                    ? meta.hasCustomModelDataComponent() && this.customModelData.equals(meta.customModelData)
                    : !meta.hasCustomModelDataComponent()
            )
            && (this.hasEnchantable() ? meta.hasEnchantable() && this.enchantableValue.equals(meta.enchantableValue) : !meta.hasEnchantable())
            && (this.hasBlockData() ? meta.hasBlockData() && this.blockData.equals(meta.blockData) : !meta.hasBlockData())
            && (this.hasRepairCost() ? meta.hasRepairCost() && this.repairCost == meta.repairCost : !meta.hasRepairCost())
            && (
                this.attributeModifiers != null
                    ? meta.attributeModifiers != null && compareModifiers(this.attributeModifiers, meta.attributeModifiers)
                    : meta.attributeModifiers == null
            )
            && this.unhandledTags.equals(meta.unhandledTags)
            && this.removedTags.equals(meta.removedTags)
            && Objects.equals(this.customTag, meta.customTag)
            && this.persistentDataContainer.equals(meta.persistentDataContainer)
            && Objects.equals(this.tooltipDisplay, meta.tooltipDisplay)
            && this.isHideTooltip() == meta.isHideTooltip()
            && (this.hasTooltipStyle() ? meta.hasTooltipStyle() && this.tooltipStyle.equals(meta.tooltipStyle) : !meta.hasTooltipStyle())
            && (this.hasItemModel() ? meta.hasItemModel() && this.itemModel.equals(meta.itemModel) : !meta.hasItemModel())
            && this.isUnbreakable() == meta.isUnbreakable()
            && (
                this.hasEnchantmentGlintOverride()
                    ? meta.hasEnchantmentGlintOverride() && this.enchantmentGlintOverride.equals(meta.enchantmentGlintOverride)
                    : !meta.hasEnchantmentGlintOverride()
            )
            && this.glider == meta.glider
            && (this.hasDamageResistant() ? meta.hasDamageResistant() && this.damageResistant.equals(meta.damageResistant) : !meta.hasDamageResistant())
            && (this.hasMaxStackSize() ? meta.hasMaxStackSize() && this.maxStackSize.equals(meta.maxStackSize) : !meta.hasMaxStackSize())
            && this.rarity == meta.rarity
            && (this.hasUseRemainder() ? meta.hasUseRemainder() && this.useRemainder.equals(meta.useRemainder) : !meta.hasUseRemainder())
            && (this.hasUseCooldown() ? meta.hasUseCooldown() && this.useCooldown.equals(meta.useCooldown) : !meta.hasUseCooldown())
            && (this.hasFood() ? meta.hasFood() && this.food.equals(meta.food) : !meta.hasFood())
            && (this.hasTool() ? meta.hasTool() && this.tool.equals(meta.tool) : !meta.hasTool())
            && (this.hasEquippable() ? meta.hasEquippable() && this.equippable.equals(meta.equippable) : !meta.hasEquippable())
            && (this.hasJukeboxPlayable() ? meta.hasJukeboxPlayable() && this.jukebox.equals(meta.jukebox) : !meta.hasJukeboxPlayable())
            && Objects.equals(this.damage, meta.damage)
            && (this.hasMaxDamage() ? meta.hasMaxDamage() && this.maxDamage.equals(meta.maxDamage) : !meta.hasMaxDamage())
            && (
                this.canPlaceOnPredicates != null
                    ? meta.canPlaceOnPredicates != null && this.canPlaceOnPredicates.equals(meta.canPlaceOnPredicates)
                    : meta.canPlaceOnPredicates == null
            )
            && (
                this.canBreakPredicates != null
                    ? meta.canBreakPredicates != null && this.canBreakPredicates.equals(meta.canBreakPredicates)
                    : meta.canBreakPredicates == null
            )
            && this.version == meta.version;
    }

    @Overridden
    boolean notUncommon(CraftMetaItem meta) {
        return true;
    }

    @Override
    public final int hashCode() {
        return this.applyHash();
    }

    @Overridden
    int applyHash() {
        int hash = 3;
        hash = 61 * hash + (this.hasDisplayName() ? this.displayName.hashCode() : 0);
        hash = 61 * hash + (this.hasItemName() ? this.itemName.hashCode() : 0);
        hash = 61 * hash + (this.lore != null ? this.lore.hashCode() : 0);
        hash = 61 * hash + (this.hasCustomModelDataComponent() ? this.customModelData.hashCode() : 0);
        hash = 61 * hash + (this.hasEnchantable() ? this.enchantableValue.hashCode() : 0);
        hash = 61 * hash + (this.hasBlockData() ? this.blockData.hashCode() : 0);
        hash = 61 * hash + (this.hasEnchants() ? this.enchantments.hashCode() : 0);
        hash = 61 * hash + (this.hasRepairCost() ? this.repairCost : 0);
        hash = 61 * hash + this.unhandledTags.hashCode();
        hash = 61 * hash + this.removedTags.hashCode();
        hash = 61 * hash + (this.customTag != null ? this.customTag.hashCode() : 0);
        hash = 61 * hash + (!this.persistentDataContainer.isEmpty() ? this.persistentDataContainer.hashCode() : 0);
        hash = 61 * hash + (this.tooltipDisplay != null ? this.tooltipDisplay.hashCode() : 0);
        hash = 61 * hash + (this.isHideTooltip() ? 1231 : 1237);
        hash = 61 * hash + (this.hasTooltipStyle() ? this.tooltipStyle.hashCode() : 0);
        hash = 61 * hash + (this.hasItemModel() ? this.itemModel.hashCode() : 0);
        hash = 61 * hash + (this.isUnbreakable() ? 1231 : 1237);
        hash = 61 * hash + (this.hasEnchantmentGlintOverride() ? this.enchantmentGlintOverride.hashCode() : 0);
        hash = 61 * hash + (this.isGlider() ? 1231 : 1237);
        hash = 61 * hash + (this.hasDamageResistant() ? this.damageResistant.hashCode() : 0);
        hash = 61 * hash + (this.hasMaxStackSize() ? this.maxStackSize.hashCode() : 0);
        hash = 61 * hash + (this.hasRarity() ? this.rarity.hashCode() : 0);
        hash = 61 * hash + (this.hasUseRemainder() ? this.useRemainder.hashCode() : 0);
        hash = 61 * hash + (this.hasUseCooldown() ? this.useCooldown.hashCode() : 0);
        hash = 61 * hash + (this.hasFood() ? this.food.hashCode() : 0);
        hash = 61 * hash + (this.hasTool() ? this.tool.hashCode() : 0);
        hash = 61 * hash + (this.hasJukeboxPlayable() ? this.jukebox.hashCode() : 0);
        hash = 61 * hash + (this.hasEquippable() ? this.equippable.hashCode() : 0);
        hash = 61 * hash + (this.hasDamageValue() ? this.damage : -1);
        hash = 61 * hash + (this.hasMaxDamage() ? this.maxDamage.hashCode() : 0);
        hash = 61 * hash + (this.attributeModifiers != null ? this.attributeModifiers.hashCode() : 0);
        hash = 61 * hash + (this.canPlaceOnPredicates != null ? this.canPlaceOnPredicates.hashCode() : 0);
        hash = 61 * hash + (this.canBreakPredicates != null ? this.canBreakPredicates.hashCode() : 0);
        return 61 * hash + this.version;
    }

    @Overridden
    public CraftMetaItem clone() {
        try {
            CraftMetaItem clone = (CraftMetaItem)super.clone();
            if (this.lore != null) {
                clone.lore = new ArrayList<>(this.lore);
            }

            if (this.hasCustomModelDataComponent()) {
                clone.customModelData = new CraftCustomModelDataComponent(this.customModelData);
            }

            clone.enchantableValue = this.enchantableValue;
            clone.blockData = this.blockData;
            if (this.enchantments != null) {
                clone.enchantments = new CraftMetaItem.EnchantmentMap(this.enchantments);
            }

            if (this.attributeModifiers != null) {
                clone.attributeModifiers = LinkedHashMultimap.create(this.attributeModifiers);
            }

            if (this.customTag != null) {
                clone.customTag = this.customTag.copy();
            }

            clone.removedTags = Sets.newHashSet(this.removedTags);
            clone.persistentDataContainer = new CraftPersistentDataContainer(this.persistentDataContainer.getTagsCloned(), DATA_TYPE_REGISTRY);
            if (this.tooltipDisplay != null) {
                clone.tooltipDisplay = new TooltipDisplay(
                    this.tooltipDisplay.hideTooltip(), new ReferenceLinkedOpenHashSet(this.tooltipDisplay.hiddenComponents())
                );
            }

            clone.tooltipStyle = this.tooltipStyle;
            clone.itemModel = this.itemModel;
            clone.unbreakable = this.unbreakable;
            clone.enchantmentGlintOverride = this.enchantmentGlintOverride;
            clone.glider = this.glider;
            clone.damageResistant = this.damageResistant;
            clone.maxStackSize = this.maxStackSize;
            clone.rarity = this.rarity;
            if (this.hasUseRemainder()) {
                clone.useRemainder = this.useRemainder.clone();
            }

            if (this.hasUseCooldown()) {
                clone.useCooldown = new CraftUseCooldownComponent(this.useCooldown);
            }

            if (this.hasFood()) {
                clone.food = new CraftFoodComponent(this.food);
            }

            if (this.hasTool()) {
                clone.tool = new CraftToolComponent(this.tool);
            }

            if (this.hasEquippable()) {
                clone.equippable = new CraftEquippableComponent(this.equippable);
            }

            if (this.hasJukeboxPlayable()) {
                clone.jukebox = new CraftJukeboxComponent(this.jukebox);
            }

            clone.damage = this.damage;
            clone.maxDamage = this.maxDamage;
            clone.version = this.version;
            if (this.canPlaceOnPredicates != null) {
                clone.canPlaceOnPredicates = List.copyOf(this.canPlaceOnPredicates);
            }

            if (this.canBreakPredicates != null) {
                clone.canBreakPredicates = List.copyOf(this.canBreakPredicates);
            }

            return clone;
        } catch (CloneNotSupportedException var2) {
            throw new Error(var2);
        }
    }

    public final Map<String, Object> serialize() {
        Builder<String, Object> map = ImmutableMap.builder();
        map.put("meta-type", SerializableMeta.classMap.get(this.getClass()));
        this.serialize(map);
        return map.build();
    }

    @Overridden
    Builder<String, Object> serialize(Builder<String, Object> builder) {
        if (this.hasDisplayName()) {
            builder.put(NAME.BUKKIT, CraftChatMessage.toJSON(this.displayName));
        }

        if (this.hasItemName()) {
            builder.put(ITEM_NAME.BUKKIT, CraftChatMessage.toJSON(this.itemName));
        }

        if (this.hasLore()) {
            List<String> jsonLore = new ArrayList<>();

            for (net.minecraft.network.chat.Component component : this.lore) {
                jsonLore.add(CraftChatMessage.toJSON(component));
            }

            builder.put(LORE.BUKKIT, jsonLore);
        }

        if (this.hasCustomModelDataComponent()) {
            builder.put(CUSTOM_MODEL_DATA.BUKKIT, this.customModelData);
        }

        if (this.hasEnchantable()) {
            builder.put(ENCHANTABLE.BUKKIT, this.enchantableValue);
        }

        if (this.hasBlockData()) {
            builder.put(BLOCK_DATA.BUKKIT, this.blockData);
        }

        serializeEnchantments(this.enchantments, builder, ENCHANTMENTS);
        serializeModifiers(this.attributeModifiers, builder, ATTRIBUTES);
        if (this.hasRepairCost()) {
            builder.put(REPAIR.BUKKIT, this.repairCost);
        }

        List<String> hideFlags = new ArrayList<>();

        for (ItemFlag hideFlagEnum : this.getItemFlags()) {
            hideFlags.add(CraftItemFlag.bukkitToString(hideFlagEnum));
        }

        if (!hideFlags.isEmpty()) {
            builder.put(HIDEFLAGS.BUKKIT, hideFlags);
        }

        if (this.hasTooltipStyle()) {
            builder.put(TOOLTIP_STYLE.BUKKIT, this.tooltipStyle.toString());
        }

        if (this.hasItemModel()) {
            builder.put(ITEM_MODEL.BUKKIT, this.itemModel.toString());
        }

        if (this.isUnbreakable()) {
            builder.put(UNBREAKABLE.BUKKIT, this.unbreakable);
        }

        if (this.hasEnchantmentGlintOverride()) {
            builder.put(ENCHANTMENT_GLINT_OVERRIDE.BUKKIT, this.enchantmentGlintOverride);
        }

        if (this.isGlider()) {
            builder.put(GLIDER.BUKKIT, this.glider);
        }

        if (this.hasDamageResistant()) {
            builder.put(DAMAGE_RESISTANT.BUKKIT, this.damageResistant.location().toString());
        }

        if (this.hasMaxStackSize()) {
            builder.put(MAX_STACK_SIZE.BUKKIT, this.maxStackSize);
        }

        if (this.hasRarity()) {
            builder.put(RARITY.BUKKIT, this.rarity.name());
        }

        if (this.hasUseRemainder()) {
            builder.put(USE_REMAINDER.BUKKIT, this.useRemainder);
        }

        if (this.hasUseCooldown()) {
            builder.put(USE_COOLDOWN.BUKKIT, this.useCooldown);
        }

        if (this.hasFood()) {
            builder.put(FOOD.BUKKIT, this.food);
        }

        if (this.hasTool()) {
            builder.put(TOOL.BUKKIT, this.tool);
        }

        if (this.hasEquippable()) {
            builder.put(EQUIPPABLE.BUKKIT, this.equippable);
        }

        if (this.hasJukeboxPlayable()) {
            builder.put(JUKEBOX_PLAYABLE.BUKKIT, this.jukebox);
        }

        if (this.hasDamageValue()) {
            builder.put(DAMAGE.BUKKIT, this.damage);
        }

        if (this.hasMaxDamage()) {
            builder.put(MAX_DAMAGE.BUKKIT, this.maxDamage);
        }

        Map<String, net.minecraft.nbt.Tag> internalTags = new HashMap<>();
        this.serializeInternal(internalTags);
        if (!internalTags.isEmpty()) {
            CompoundTag internal = new CompoundTag();

            for (Entry<String, net.minecraft.nbt.Tag> e : internalTags.entrySet()) {
                internal.put(e.getKey(), e.getValue());
            }

            try {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                NbtIo.writeCompressed(internal, buf);
                builder.put("internal", Base64.getEncoder().encodeToString(buf.toByteArray()));
            } catch (IOException var14) {
                LOGGER.error("Failed to write internal tag for item", var14);
            }
        }

        boolean canBreakAddToUnhandled = this.canBreakPredicates != null && !this.canBreakPredicates.isEmpty();
        if (canBreakAddToUnhandled) {
            this.unhandledTags.set(DataComponents.CAN_BREAK, new AdventureModePredicate(this.canBreakPredicates));
        }

        boolean canPlaceOnAddToUnhandled = this.canPlaceOnPredicates != null && !this.canPlaceOnPredicates.isEmpty();
        if (canPlaceOnAddToUnhandled) {
            this.unhandledTags.set(DataComponents.CAN_PLACE_ON, new AdventureModePredicate(this.canPlaceOnPredicates));
        }

        if (!this.unhandledTags.isEmpty()) {
            net.minecraft.nbt.Tag unhandled = (net.minecraft.nbt.Tag)DataComponentPatch.CODEC
                .encodeStart(CraftRegistry.getMinecraftRegistry().createSerializationContext(NbtOps.INSTANCE), this.unhandledTags.build())
                .getOrThrow(IllegalStateException::new);

            try {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                NbtIo.writeCompressed((CompoundTag)unhandled, buf);
                builder.put("unhandled", Base64.getEncoder().encodeToString(buf.toByteArray()));
            } catch (IOException var13) {
                LOGGER.error("Failed to write unhandled tag for item", var13);
            }
        }

        if (canBreakAddToUnhandled) {
            this.unhandledTags.clear(DataComponents.CAN_BREAK);
        }

        if (canPlaceOnAddToUnhandled) {
            this.unhandledTags.clear(DataComponents.CAN_PLACE_ON);
        }

        if (!this.removedTags.isEmpty()) {
            RegistryAccess registryAccess = CraftRegistry.getMinecraftRegistry();
            Registry<DataComponentType<?>> componentTypeRegistry = registryAccess.lookupOrThrow(Registries.DATA_COMPONENT_TYPE);
            List<String> removedTags = new ArrayList<>();

            for (DataComponentType<?> removed : this.removedTags) {
                String componentKey = ((ResourceKey)componentTypeRegistry.getResourceKey(removed).orElseThrow()).identifier().toString();
                removedTags.add(componentKey);
            }

            builder.put("removed", removedTags);
        }

        if (!this.persistentDataContainer.isEmpty()) {
            builder.put(BUKKIT_CUSTOM_TAG.BUKKIT, this.persistentDataContainer.serialize());
        }

        if (this.customTag != null) {
            try {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                NbtIo.writeCompressed(this.customTag, buf);
                builder.put("custom", Base64.getEncoder().encodeToString(buf.toByteArray()));
            } catch (IOException var12) {
                LOGGER.error("Failed to write custom tag for item", var12);
            }
        }

        return builder;
    }

    void serializeInternal(Map<String, net.minecraft.nbt.Tag> unhandledTags) {
    }

    static void serializeEnchantments(Map<Enchantment, Integer> enchantments, Builder<String, Object> builder, CraftMetaItem.ItemMetaKey key) {
        if (enchantments != null && !enchantments.isEmpty()) {
            Builder<String, Integer> enchants = ImmutableMap.builder();

            for (Entry<? extends Enchantment, Integer> enchant : enchantments.entrySet()) {
                enchants.put(CraftEnchantment.bukkitToString(enchant.getKey()), enchant.getValue());
            }

            builder.put(key.BUKKIT, enchants.build());
        }
    }

    static void serializeModifiers(Multimap<Attribute, AttributeModifier> modifiers, Builder<String, Object> builder, CraftMetaItem.ItemMetaKey key) {
        if (modifiers != null) {
            Map<String, List<Object>> mods = new LinkedHashMap<>();

            for (Entry<Attribute, AttributeModifier> entry : modifiers.entries()) {
                if (entry.getKey() != null) {
                    Collection<AttributeModifier> modCollection = modifiers.get(entry.getKey());
                    if (modCollection != null && !modCollection.isEmpty()) {
                        mods.put(CraftAttribute.bukkitToString(entry.getKey()), new ArrayList<>(modCollection));
                    }
                }
            }

            builder.put(key.BUKKIT, mods);
        }
    }

    static void safelyAdd(Iterable<?> addFrom, Collection<net.minecraft.network.chat.Component> addTo, boolean possiblyJsonInput) {
        if (addFrom != null) {
            for (Object object : addFrom) {
                if (object instanceof BaseComponent[] baseComponentArr) {
                    addTo.add(CraftChatMessage.bungeeToVanilla(baseComponentArr));
                } else if (!(object instanceof String)) {
                    if (object != null) {
                        throw new IllegalArgumentException(addFrom + " cannot contain non-string " + object.getClass().getName());
                    }

                    addTo.add(net.minecraft.network.chat.Component.empty());
                } else {
                    String entry = object.toString();
                    net.minecraft.network.chat.Component component = possiblyJsonInput
                        ? CraftChatMessage.fromJSONOrString(entry)
                        : CraftChatMessage.fromStringOrNull(entry);
                    if (component != null) {
                        addTo.add(component);
                    } else {
                        addTo.add(net.minecraft.network.chat.Component.empty());
                    }
                }
            }
        }
    }

    static boolean checkConflictingEnchants(Map<Enchantment, Integer> enchantments, Enchantment ench) {
        if (enchantments != null && !enchantments.isEmpty()) {
            for (Enchantment enchant : enchantments.keySet()) {
                if (enchant.conflictsWith(ench)) {
                    return true;
                }
            }

            return false;
        } else {
            return false;
        }
    }

    @Override
    public final String toString() {
        return (String)SerializableMeta.classMap.get(this.getClass()) + "_META:" + this.serialize();
    }

    public int getVersion() {
        return this.version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public static Set<DataComponentType<?>> getTopLevelHandledDcts(Class<? extends CraftMetaItem> clazz) {
        synchronized (HANDLED_DCTS_PER_TYPE) {
            if (HANDLED_DCTS_PER_TYPE.isEmpty()) {
                Map<Class<? extends CraftMetaItem>, Set<DataComponentType<?>>> map = new HashMap<>();
                map.put(CraftMetaArmor.class, Set.of(CraftMetaArmor.TRIM.TYPE));
                map.put(CraftMetaArmorStand.class, Set.of(CraftMetaArmorStand.ENTITY_TAG.TYPE));
                map.put(CraftMetaAxolotlBucket.class, Set.of(CraftMetaAxolotlBucket.ENTITY_TAG.TYPE, CraftMetaAxolotlBucket.BUCKET_ENTITY_TAG.TYPE));
                map.put(CraftMetaBanner.class, Set.of(CraftMetaBanner.PATTERNS.TYPE));
                map.put(CraftMetaShield.class, Set.of(CraftMetaShield.BASE_COLOR.TYPE, CraftMetaBanner.PATTERNS.TYPE));
                map.put(CraftMetaBlockState.class, Set.of(CraftMetaBlockState.BLOCK_ENTITY_TAG.TYPE));
                map.put(CraftMetaBook.class, Set.of(CraftMetaBook.BOOK_CONTENT.TYPE));
                map.put(CraftMetaBookSigned.class, Set.of(CraftMetaBookSigned.BOOK_CONTENT.TYPE));
                map.put(CraftMetaBundle.class, Set.of(CraftMetaBundle.ITEMS.TYPE));
                map.put(CraftMetaCharge.class, Set.of(CraftMetaCharge.EXPLOSION.TYPE));
                map.put(CraftMetaColorableArmor.class, Set.of(CraftMetaArmor.TRIM.TYPE, CraftMetaLeatherArmor.COLOR.TYPE));
                map.put(CraftMetaCompass.class, Set.of(CraftMetaCompass.LODESTONE_TARGET.TYPE));
                map.put(CraftMetaCrossbow.class, Set.of(CraftMetaCrossbow.CHARGED_PROJECTILES.TYPE));
                map.put(CraftMetaEnchantedBook.class, Set.of(CraftMetaEnchantedBook.STORED_ENCHANTMENTS.TYPE));
                map.put(CraftMetaEntityTag.class, Set.of(CraftMetaEntityTag.ENTITY_TAG.TYPE));
                map.put(CraftMetaFirework.class, Set.of(CraftMetaFirework.FIREWORKS.TYPE));
                map.put(CraftMetaKnowledgeBook.class, Set.of(CraftMetaKnowledgeBook.BOOK_RECIPES.TYPE));
                map.put(CraftMetaLeatherArmor.class, Set.of(CraftMetaLeatherArmor.COLOR.TYPE));
                map.put(CraftMetaMap.class, Set.of(CraftMetaMap.MAP_COLOR.TYPE, CraftMetaMap.MAP_POST_PROCESSING.TYPE, CraftMetaMap.MAP_ID.TYPE));
                map.put(CraftMetaMusicInstrument.class, Set.of(CraftMetaMusicInstrument.GOAT_HORN_INSTRUMENT.TYPE));
                map.put(CraftMetaOminousBottle.class, Set.of(CraftMetaOminousBottle.OMINOUS_BOTTLE_AMPLIFIER.TYPE));
                map.put(CraftMetaPotion.class, Set.of(CraftMetaPotion.POTION_CONTENTS.TYPE));
                map.put(CraftMetaSkull.class, Set.of(CraftMetaSkull.SKULL_PROFILE.TYPE, CraftMetaSkull.NOTE_BLOCK_SOUND.TYPE));
                map.put(CraftMetaSpawnEgg.class, Set.of(CraftMetaSpawnEgg.ENTITY_TAG.TYPE));
                map.put(CraftMetaSuspiciousStew.class, Set.of(CraftMetaSuspiciousStew.EFFECTS.TYPE));
                map.put(
                    CraftMetaTropicalFishBucket.class, Set.of(CraftMetaTropicalFishBucket.ENTITY_TAG.TYPE, CraftMetaTropicalFishBucket.BUCKET_ENTITY_TAG.TYPE)
                );

                for (Entry<Class<? extends CraftMetaItem>, Set<DataComponentType<?>>> entry : map.entrySet()) {
                    ArrayList<DataComponentType<?>> topLevelTags = new ArrayList<>(entry.getValue());
                    topLevelTags.addAll(DEFAULT_HANDLED_DCTS);
                    HANDLED_DCTS_PER_TYPE.put(entry.getKey(), Set.copyOf(topLevelTags));
                }
            }

            return HANDLED_DCTS_PER_TYPE.getOrDefault(clazz, DEFAULT_HANDLED_DCTS);
        }
    }

    protected static <T> Optional<? extends T> getOrEmpty(DataComponentPatch tag, CraftMetaItem.ItemMetaKeyType<T> type) {
        return getOrEmpty(tag, type.TYPE);
    }

    protected static <T> Optional<? extends T> getOrEmpty(DataComponentPatch tag, DataComponentType<T> type) {
        Optional<? extends T> result = tag.get(type);
        return result != null ? result : Optional.empty();
    }

    public Set<Material> getCanDestroy() {
        return !this.hasDestroyableKeys() ? Collections.emptySet() : convertToLegacyMaterial(this.canBreakPredicates);
    }

    public void setCanDestroy(Set<Material> canDestroy) {
        Preconditions.checkArgument(canDestroy != null, "Cannot replace with null set!");
        this.canBreakPredicates = convertFromLegacyMaterial(canDestroy);
    }

    public Set<Material> getCanPlaceOn() {
        return !this.hasPlaceableKeys() ? Collections.emptySet() : convertToLegacyMaterial(this.canPlaceOnPredicates);
    }

    public void setCanPlaceOn(Set<Material> canPlaceOn) {
        Preconditions.checkArgument(canPlaceOn != null, "Cannot replace with null set!");
        this.canPlaceOnPredicates = convertFromLegacyMaterial(canPlaceOn);
    }

    private static List<BlockPredicate> convertFromLegacyMaterial(Collection<Material> materials) {
        Registry<Block> blockRegistry = CraftRegistry.getMinecraftRegistry().lookupOrThrow(Registries.BLOCK);
        return materials.stream()
            .map(
                m -> net.minecraft.advancements.criterion.BlockPredicate.Builder.block()
                    .of(blockRegistry, new Block[]{CraftBlockType.bukkitToMinecraft(m)})
                    .build()
            )
            .toList();
    }

    private static Set<Material> convertToLegacyMaterial(List<BlockPredicate> predicates) {
        return predicates.stream()
            .flatMap(p -> p.blocks().map(HolderSet::stream).orElse(Stream.empty()))
            .map(holder -> CraftBlockType.minecraftToBukkit((Block)holder.value()))
            .collect(Collectors.toSet());
    }

    public Set<Namespaced> getDestroyableKeys() {
        return !this.hasDestroyableKeys() ? Collections.emptySet() : convertToLegacyNamespaced(this.canBreakPredicates);
    }

    public void setDestroyableKeys(Collection<Namespaced> canDestroy) {
        Preconditions.checkArgument(canDestroy != null, "Cannot replace with null collection!");
        Preconditions.checkArgument(ofAcceptableType(canDestroy), "Can only use NamespacedKey or NamespacedTag objects!");
        this.canBreakPredicates = convertFromLegacyNamespaced(canDestroy);
    }

    public Set<Namespaced> getPlaceableKeys() {
        return !this.hasPlaceableKeys() ? Collections.emptySet() : convertToLegacyNamespaced(this.canPlaceOnPredicates);
    }

    public void setPlaceableKeys(Collection<Namespaced> canPlaceOn) {
        Preconditions.checkArgument(canPlaceOn != null, "Cannot replace with null collection!");
        Preconditions.checkArgument(ofAcceptableType(canPlaceOn), "Can only use NamespacedKey or NamespacedTag objects!");
        this.canPlaceOnPredicates = convertFromLegacyNamespaced(canPlaceOn);
    }

    private static List<BlockPredicate> convertFromLegacyNamespaced(Collection<Namespaced> namespaceds) {
        List<BlockPredicate> predicates = new ArrayList<>();
        Registry<Block> blockRegistry = CraftRegistry.getMinecraftRegistry().lookupOrThrow(Registries.BLOCK);

        for (Namespaced namespaced : namespaceds) {
            if (namespaced instanceof NamespacedKey key) {
                predicates.add(
                    net.minecraft.advancements.criterion.BlockPredicate.Builder.block()
                        .of(
                            blockRegistry,
                            new Block[]{CraftBlockType.bukkitToMinecraft(Objects.requireNonNull((Material)org.bukkit.Registry.MATERIAL.get(key)))}
                        )
                        .build()
                );
            } else if (namespaced instanceof NamespacedTag tag) {
                predicates.add(
                    net.minecraft.advancements.criterion.BlockPredicate.Builder.block()
                        .of(blockRegistry, TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(tag.getNamespace(), tag.getKey())))
                        .build()
                );
            }
        }

        return predicates;
    }

    private static Set<Namespaced> convertToLegacyNamespaced(Collection<BlockPredicate> predicates) {
        Set<Namespaced> namespaceds = Sets.newHashSet();

        for (BlockPredicate predicate : predicates) {
            if (!predicate.blocks().isEmpty()) {
                HolderSet<Block> holders = (HolderSet<Block>)predicate.blocks().get();
                if (holders instanceof Named<Block> named) {
                    namespaceds.add(new NamespacedTag(named.key().location().getNamespace(), named.key().location().getPath()));
                } else {
                    holders.forEach(
                        h -> h.unwrapKey().ifPresent(key -> namespaceds.add(new NamespacedKey(key.identifier().getNamespace(), key.identifier().getPath())))
                    );
                }
            }
        }

        return namespaceds;
    }

    public boolean hasPlaceableKeys() {
        return this.canPlaceOnPredicates != null;
    }

    public boolean hasDestroyableKeys() {
        return this.canBreakPredicates != null;
    }

    private static boolean ofAcceptableType(Collection<Namespaced> namespacedResources) {
        for (Namespaced resource : namespacedResources) {
            if (!(resource instanceof NamespacedKey) && !(resource instanceof NamespacedTag)) {
                return false;
            }
        }

        return true;
    }

    abstract static class Applicator {
        final net.minecraft.core.component.DataComponentPatch.Builder builder = DataComponentPatch.builder();

        void skullCallback(ResolvableProfile resolvableProfile) {
        }

        <T> CraftMetaItem.Applicator put(CraftMetaItem.ItemMetaKeyType<T> key, T value) {
            this.builder.set(key.TYPE, value);
            return this;
        }

        DataComponentPatch build() {
            return this.builder.build();
        }
    }

    private static class EnchantmentMap extends TreeMap<Enchantment, Integer> {
        private EnchantmentMap(Map<Enchantment, Integer> enchantments) {
            this();
            this.putAll(enchantments);
        }

        private EnchantmentMap() {
            super(Comparator.comparing(o -> o.getKey().toString()));
        }

        public CraftMetaItem.EnchantmentMap clone() {
            return (CraftMetaItem.EnchantmentMap)super.clone();
        }
    }

    static class ItemMetaKey {
        final String BUKKIT;
        final String NBT;

        ItemMetaKey(String both) {
            this(both, both);
        }

        ItemMetaKey(String nbt, String bukkit) {
            this.NBT = nbt;
            this.BUKKIT = bukkit;
        }

        @Retention(RetentionPolicy.SOURCE)
        @Target(ElementType.FIELD)
        @interface Specific {
            CraftMetaItem.ItemMetaKey.Specific.To value();

            public static enum To {
                BUKKIT,
                NBT;
            }
        }
    }

    static final class ItemMetaKeyType<T> extends CraftMetaItem.ItemMetaKey {
        final DataComponentType<T> TYPE;

        ItemMetaKeyType(DataComponentType<T> type) {
            this(type, null, null);
        }

        ItemMetaKeyType(DataComponentType<T> type, String both) {
            this(type, both, both);
        }

        ItemMetaKeyType(DataComponentType<T> type, String nbt, String bukkit) {
            super(nbt, bukkit);
            this.TYPE = type;
        }
    }
}
