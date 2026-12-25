package org.bukkit.attribute;

import com.google.common.base.Preconditions;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.util.NumberConversions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class AttributeModifier implements ConfigurationSerializable, Keyed {
    private static final Pattern UUID_PATTERN = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");
    private final NamespacedKey key;
    private final double amount;
    private final AttributeModifier.Operation operation;
    private final EquipmentSlotGroup slot;

    @Deprecated(since = "1.21", forRemoval = true)
    public AttributeModifier(@NotNull String name, double amount, @NotNull AttributeModifier.Operation operation) {
        this(UUID.randomUUID(), name, amount, operation);
    }

    @Deprecated(since = "1.21", forRemoval = true)
    public AttributeModifier(@NotNull UUID uuid, @NotNull String name, double amount, @NotNull AttributeModifier.Operation operation) {
        this(uuid, name, amount, operation, (EquipmentSlot)null);
    }

    @Deprecated(since = "1.21", forRemoval = true)
    public AttributeModifier(
        @NotNull UUID uuid, @NotNull String name, double amount, @NotNull AttributeModifier.Operation operation, @Nullable EquipmentSlot slot
    ) {
        this(uuid, name, amount, operation, slot == null ? EquipmentSlotGroup.ANY : slot.getGroup());
    }

    @Deprecated(since = "1.21", forRemoval = true)
    public AttributeModifier(
        @NotNull UUID uuid, @NotNull String name, double amount, @NotNull AttributeModifier.Operation operation, @NotNull EquipmentSlotGroup slot
    ) {
        this(NamespacedKey.fromString(uuid.toString()), amount, operation, slot);
    }

    public AttributeModifier(@NotNull NamespacedKey key, double amount, @NotNull AttributeModifier.Operation operation) {
        this(key, amount, operation, EquipmentSlotGroup.ANY);
    }

    public AttributeModifier(@NotNull NamespacedKey key, double amount, @NotNull AttributeModifier.Operation operation, @NotNull EquipmentSlotGroup slot) {
        Preconditions.checkArgument(key != null, "Key cannot be null");
        Preconditions.checkArgument(operation != null, "Operation cannot be null");
        Preconditions.checkArgument(slot != null, "EquipmentSlotGroup cannot be null");
        this.key = key;
        this.amount = amount;
        this.operation = operation;
        this.slot = slot;
    }

    @Deprecated(since = "1.21", forRemoval = true)
    @NotNull
    public UUID getUniqueId() {
        NamespacedKey namespacedKey = this.getKey();
        if (namespacedKey.getNamespace().equals("minecraft")) {
            String key = namespacedKey.getKey();
            if (key.length() == 36 && UUID_PATTERN.matcher(key).matches()) {
                return UUID.fromString(key);
            }
        }

        return UUID.nameUUIDFromBytes(namespacedKey.toString().getBytes(StandardCharsets.UTF_8));
    }

    @NotNull
    @Override
    public NamespacedKey getKey() {
        return this.key;
    }

    @NotNull
    public String getName() {
        return this.key.getKey();
    }

    public double getAmount() {
        return this.amount;
    }

    @NotNull
    public AttributeModifier.Operation getOperation() {
        return this.operation;
    }

    @Deprecated(since = "1.20.5")
    @Nullable
    public EquipmentSlot getSlot() {
        return this.slot == EquipmentSlotGroup.ANY ? null : this.slot.getExample();
    }

    @NotNull
    public EquipmentSlotGroup getSlotGroup() {
        return this.slot;
    }

    @NotNull
    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> data = new HashMap<>();
        data.put("key", this.key.toString());
        data.put("operation", this.operation.ordinal());
        data.put("amount", this.amount);
        if (this.slot != null && this.slot != EquipmentSlotGroup.ANY) {
            data.put("slot", this.slot.toString());
        }

        return data;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof AttributeModifier mod)) {
            return false;
        } else {
            boolean slots = this.slot != null ? this.slot == mod.slot : mod.slot == null;
            return this.key.equals(mod.key) && this.amount == mod.amount && this.operation == mod.operation && slots;
        }
    }

    @Override
    public int hashCode() {
        int hash = 5;
        hash = 17 * hash + Objects.hashCode(this.key);
        hash = 17 * hash + (int)(Double.doubleToLongBits(this.amount) ^ Double.doubleToLongBits(this.amount) >>> 32);
        hash = 17 * hash + Objects.hashCode(this.operation);
        return 17 * hash + Objects.hashCode(this.slot);
    }

    @Override
    public String toString() {
        return "AttributeModifier{key="
            + this.key.toString()
            + ", operation="
            + this.operation.name()
            + ", amount="
            + this.amount
            + ", slot="
            + (this.slot != null ? this.slot.toString() : "")
            + "}";
    }

    @NotNull
    public static AttributeModifier deserialize(@NotNull Map<String, Object> args) {
        NamespacedKey key;
        if (args.containsKey("uuid")) {
            key = NamespacedKey.fromString((String)args.get("uuid"));
        } else {
            key = NamespacedKey.fromString((String)args.get("key"));
        }

        if (args.containsKey("slot")) {
            EquipmentSlotGroup slotGroup = EquipmentSlotGroup.getByName(args.get("slot").toString().toLowerCase(Locale.ROOT));
            if (slotGroup == null) {
                slotGroup = EquipmentSlotGroup.ANY;
                EquipmentSlot slot = EquipmentSlot.valueOf(args.get("slot").toString().toUpperCase(Locale.ROOT));
                if (slot != null) {
                    slotGroup = slot.getGroup();
                }
            }

            return new AttributeModifier(
                key,
                NumberConversions.toDouble(args.get("amount")),
                AttributeModifier.Operation.values()[NumberConversions.toInt(args.get("operation"))],
                slotGroup
            );
        } else {
            return new AttributeModifier(
                key,
                NumberConversions.toDouble(args.get("amount")),
                AttributeModifier.Operation.values()[NumberConversions.toInt(args.get("operation"))],
                EquipmentSlotGroup.ANY
            );
        }
    }

    public static enum Operation {
        ADD_NUMBER,
        ADD_SCALAR,
        MULTIPLY_SCALAR_1;
    }
}
