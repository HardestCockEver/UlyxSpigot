package com.destroystokyo.paper.event.player;

import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.ApiStatus.Obsolete;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Obsolete(since = "1.21.4")
public class PlayerArmorChangeEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerArmorChangeEvent.SlotType slotType;
    private final ItemStack oldItem;
    private final ItemStack newItem;

    @Internal
    public PlayerArmorChangeEvent(Player player, PlayerArmorChangeEvent.SlotType slotType, ItemStack oldItem, ItemStack newItem) {
        super(player);
        this.slotType = slotType;
        this.oldItem = oldItem;
        this.newItem = newItem;
    }

    @Deprecated(since = "1.21.4")
    public PlayerArmorChangeEvent.SlotType getSlotType() {
        return this.slotType;
    }

    public EquipmentSlot getSlot() {
        return switch (this.slotType) {
            case HEAD -> EquipmentSlot.HEAD;
            case CHEST -> EquipmentSlot.CHEST;
            case LEGS -> EquipmentSlot.LEGS;
            case FEET -> EquipmentSlot.FEET;
        };
    }

    public ItemStack getOldItem() {
        return this.oldItem;
    }

    public ItemStack getNewItem() {
        return this.newItem;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    @Deprecated(since = "1.21.4")
    public static enum SlotType {
        HEAD(
            Material.COPPER_HELMET,
            Material.NETHERITE_HELMET,
            Material.DIAMOND_HELMET,
            Material.GOLDEN_HELMET,
            Material.IRON_HELMET,
            Material.CHAINMAIL_HELMET,
            Material.LEATHER_HELMET,
            Material.CARVED_PUMPKIN,
            Material.PLAYER_HEAD,
            Material.SKELETON_SKULL,
            Material.ZOMBIE_HEAD,
            Material.CREEPER_HEAD,
            Material.WITHER_SKELETON_SKULL,
            Material.TURTLE_HELMET,
            Material.DRAGON_HEAD,
            Material.PIGLIN_HEAD
        ),
        CHEST(
            Material.COPPER_CHESTPLATE,
            Material.NETHERITE_CHESTPLATE,
            Material.DIAMOND_CHESTPLATE,
            Material.GOLDEN_CHESTPLATE,
            Material.IRON_CHESTPLATE,
            Material.CHAINMAIL_CHESTPLATE,
            Material.LEATHER_CHESTPLATE,
            Material.ELYTRA
        ),
        LEGS(
            Material.COPPER_LEGGINGS,
            Material.NETHERITE_LEGGINGS,
            Material.DIAMOND_LEGGINGS,
            Material.GOLDEN_LEGGINGS,
            Material.IRON_LEGGINGS,
            Material.CHAINMAIL_LEGGINGS,
            Material.LEATHER_LEGGINGS
        ),
        FEET(
            Material.COPPER_BOOTS,
            Material.NETHERITE_BOOTS,
            Material.DIAMOND_BOOTS,
            Material.GOLDEN_BOOTS,
            Material.IRON_BOOTS,
            Material.CHAINMAIL_BOOTS,
            Material.LEATHER_BOOTS
        );

        private final Set<Material> types;

        private SlotType(final Material... types) {
            this.types = Set.of(types);
        }

        public Set<Material> getTypes() {
            return this.types;
        }

        public static PlayerArmorChangeEvent.@Nullable SlotType getByMaterial(Material material) {
            for (PlayerArmorChangeEvent.SlotType slotType : values()) {
                if (slotType.getTypes().contains(material)) {
                    return slotType;
                }
            }

            return null;
        }

        public static boolean isEquipable(Material material) {
            return getByMaterial(material) != null;
        }
    }
}
