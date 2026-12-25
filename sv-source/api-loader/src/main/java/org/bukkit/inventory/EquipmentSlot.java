package org.bukkit.inventory;

import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public enum EquipmentSlot {
    HAND(() -> EquipmentSlotGroup.MAINHAND),
    OFF_HAND(() -> EquipmentSlotGroup.OFFHAND),
    FEET(() -> EquipmentSlotGroup.FEET),
    LEGS(() -> EquipmentSlotGroup.LEGS),
    CHEST(() -> EquipmentSlotGroup.CHEST),
    HEAD(() -> EquipmentSlotGroup.HEAD),
    BODY(() -> EquipmentSlotGroup.BODY),
    SADDLE(() -> EquipmentSlotGroup.SADDLE);

    private final Supplier<EquipmentSlotGroup> group;

    private EquipmentSlot(Supplier<EquipmentSlotGroup> group) {
        this.group = group;
    }

    @NotNull
    @Internal
    public EquipmentSlotGroup getGroup() {
        return this.group.get();
    }

    public boolean isHand() {
        return this == HAND || this == OFF_HAND;
    }

    @NotNull
    public EquipmentSlot getOppositeHand() {
        return switch (this) {
            case HAND -> OFF_HAND;
            case OFF_HAND -> HAND;
            default -> throw new IllegalArgumentException("Unable to determine an opposite hand for equipment slot: " + this.name());
        };
    }

    public boolean isArmor() {
        return this == HEAD || this == CHEST || this == LEGS || this == FEET || this == BODY;
    }
}
