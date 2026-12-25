package org.bukkit.inventory.view;

import org.bukkit.inventory.BeaconInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BeaconView extends InventoryView {
    @NotNull
    BeaconInventory getTopInventory();

    int getTier();

    @Nullable
    PotionEffectType getPrimaryEffect();

    @Nullable
    PotionEffectType getSecondaryEffect();

    void setPrimaryEffect(@Nullable PotionEffectType var1);

    void setSecondaryEffect(@Nullable PotionEffectType var1);
}
