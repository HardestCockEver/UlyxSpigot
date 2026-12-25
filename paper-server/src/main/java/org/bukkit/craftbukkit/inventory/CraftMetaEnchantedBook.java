package org.bukkit.craftbukkit.inventory;

import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableMap.Builder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

@DelegateDeserialization(SerializableMeta.class)
class CraftMetaEnchantedBook extends CraftMetaItem implements EnchantmentStorageMeta {
    static final CraftMetaItem.ItemMetaKeyType<ItemEnchantments> STORED_ENCHANTMENTS = new CraftMetaItem.ItemMetaKeyType<>(
        DataComponents.STORED_ENCHANTMENTS, "stored-enchants"
    );
    private Map<Enchantment, Integer> enchantments;

    CraftMetaEnchantedBook(CraftMetaItem meta) {
        super(meta);
        if (meta instanceof CraftMetaEnchantedBook enchantedBookMeta) {
            if (enchantedBookMeta.hasEnchants()) {
                this.enchantments = new LinkedHashMap<>(enchantedBookMeta.enchantments);
            }
        }
    }

    CraftMetaEnchantedBook(DataComponentPatch tag, Set<DataComponentType<?>> extraHandledDcts) {
        super(tag, extraHandledDcts);
        getOrEmpty(tag, STORED_ENCHANTMENTS).ifPresent(itemEnchantments -> this.enchantments = buildEnchantments(itemEnchantments));
    }

    CraftMetaEnchantedBook(Map<String, Object> map) {
        super(map);
        this.enchantments = buildEnchantments(map, STORED_ENCHANTMENTS);
    }

    @Override
    void applyToItem(CraftMetaItem.Applicator tag) {
        super.applyToItem(tag);
        this.applyEnchantments(this.enchantments, tag, STORED_ENCHANTMENTS);
    }

    @Override
    boolean isEmpty() {
        return super.isEmpty() && this.isEnchantedEmpty();
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) {
            return false;
        } else if (!(meta instanceof CraftMetaEnchantedBook other)) {
            return true;
        } else {
            return this.hasStoredEnchants() ? other.hasStoredEnchants() && this.enchantments.equals(other.enchantments) : !other.hasStoredEnchants();
        }
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) {
        return super.notUncommon(meta) && (meta instanceof CraftMetaEnchantedBook || this.isEnchantedEmpty());
    }

    @Override
    int applyHash() {
        int original;
        int hash = original = super.applyHash();
        if (this.hasStoredEnchants()) {
            hash = 61 * hash + this.enchantments.hashCode();
        }

        return original != hash ? CraftMetaEnchantedBook.class.hashCode() ^ hash : hash;
    }

    public CraftMetaEnchantedBook clone() {
        CraftMetaEnchantedBook meta = (CraftMetaEnchantedBook)super.clone();
        if (this.enchantments != null) {
            meta.enchantments = new LinkedHashMap<>(this.enchantments);
        }

        return meta;
    }

    @Override
    Builder<String, Object> serialize(Builder<String, Object> builder) {
        super.serialize(builder);
        serializeEnchantments(this.enchantments, builder, STORED_ENCHANTMENTS);
        return builder;
    }

    boolean isEnchantedEmpty() {
        return !this.hasStoredEnchants();
    }

    public boolean hasStoredEnchant(Enchantment enchant) {
        return this.hasStoredEnchants() && this.enchantments.containsKey(enchant);
    }

    public int getStoredEnchantLevel(Enchantment enchant) {
        Integer level = this.hasStoredEnchants() ? this.enchantments.get(enchant) : null;
        return level == null ? 0 : level;
    }

    public Map<Enchantment, Integer> getStoredEnchants() {
        return this.hasStoredEnchants() ? ImmutableMap.copyOf(this.enchantments) : ImmutableMap.of();
    }

    public boolean addStoredEnchant(Enchantment enchant, int level, boolean ignoreRestrictions) {
        if (this.enchantments == null) {
            this.enchantments = new LinkedHashMap<>(4);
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

    public boolean removeStoredEnchant(Enchantment enchant) {
        return this.hasStoredEnchants() && this.enchantments.remove(enchant) != null;
    }

    public boolean hasStoredEnchants() {
        return this.enchantments != null && !this.enchantments.isEmpty();
    }

    public boolean hasConflictingStoredEnchant(Enchantment enchant) {
        return checkConflictingEnchants(this.enchantments, enchant);
    }
}
