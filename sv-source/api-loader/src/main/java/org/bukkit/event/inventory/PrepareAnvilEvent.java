package org.bukkit.event.inventory;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PrepareAnvilEvent extends PrepareResultEvent {
    @Internal
    public PrepareAnvilEvent(@NotNull AnvilView inventory, @Nullable ItemStack result) {
        super(inventory, result);
    }

    @NotNull
    public AnvilInventory getInventory() {
        return (AnvilInventory)super.getInventory();
    }

    @Override
    public void setResult(@Nullable ItemStack result) {
        super.setResult(result);
    }

    @NotNull
    public AnvilView getView() {
        return (AnvilView)super.getView();
    }
}
