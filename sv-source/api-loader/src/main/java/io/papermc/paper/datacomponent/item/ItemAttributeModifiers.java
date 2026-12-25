package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.item.attribute.AttributeModifierDisplay;
import java.util.List;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemAttributeModifiers {
    @Contract(value = "-> new", pure = true)
    static ItemAttributeModifiers.Builder itemAttributes() {
        return ItemComponentTypesBridge.bridge().modifiers();
    }

    @Contract(pure = true)
    @Unmodifiable List<ItemAttributeModifiers.Entry> modifiers();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemAttributeModifiers> {
        @Contract(value = "_, _ -> this", mutates = "this")
        default ItemAttributeModifiers.Builder addModifier(Attribute attribute, AttributeModifier modifier) {
            return this.addModifier(attribute, modifier, modifier.getSlotGroup());
        }

        @Contract(value = "_, _, _ -> this", mutates = "this")
        default ItemAttributeModifiers.Builder addModifier(Attribute attribute, AttributeModifier modifier, EquipmentSlotGroup equipmentSlotGroup) {
            return this.addModifier(attribute, modifier, equipmentSlotGroup, AttributeModifierDisplay.reset());
        }

        @Contract(value = "_, _, _ -> this", mutates = "this")
        default ItemAttributeModifiers.Builder addModifier(Attribute attribute, AttributeModifier modifier, AttributeModifierDisplay display) {
            return this.addModifier(attribute, modifier, modifier.getSlotGroup(), display);
        }

        @Contract(value = "_, _, _, _ -> this", mutates = "this")
        ItemAttributeModifiers.Builder addModifier(Attribute var1, AttributeModifier var2, EquipmentSlotGroup var3, AttributeModifierDisplay var4);
    }

    @NonExtendable
    public interface Entry {
        @Contract(pure = true)
        Attribute attribute();

        @Contract(pure = true)
        AttributeModifier modifier();

        default EquipmentSlotGroup getGroup() {
            return this.modifier().getSlotGroup();
        }

        @Contract(pure = true)
        AttributeModifierDisplay display();
    }
}
