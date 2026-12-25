package org.bukkit.inventory;

import net.kyori.adventure.translation.Translatable;
import org.jetbrains.annotations.NotNull;

public enum CreativeCategory implements Translatable {
    BUILDING_BLOCKS("buildingBlocks"),
    DECORATIONS("decorations"),
    REDSTONE("redstone"),
    TRANSPORTATION("transportation"),
    MISC("misc"),
    FOOD("food"),
    TOOLS("tools"),
    COMBAT("combat"),
    BREWING("brewing");

    private final String translationKey;

    private CreativeCategory(String translationKey) {
        this.translationKey = "itemGroup." + translationKey;
    }

    @NotNull
    public String translationKey() {
        return this.translationKey;
    }
}
