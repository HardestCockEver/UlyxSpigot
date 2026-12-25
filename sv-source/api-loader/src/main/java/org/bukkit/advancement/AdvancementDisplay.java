package org.bukkit.advancement;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public interface AdvancementDisplay {
    @NotNull
    String getTitle();

    @NotNull
    String getDescription();

    @NotNull
    ItemStack getIcon();

    boolean shouldShowToast();

    boolean shouldAnnounceChat();

    boolean isHidden();

    float getX();

    float getY();

    @NotNull
    AdvancementDisplayType getType();
}
