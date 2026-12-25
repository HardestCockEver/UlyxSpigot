package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

public class PlayerRecipeBookSettingsChangeEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerRecipeBookSettingsChangeEvent.RecipeBookType recipeBookType;
    private final boolean open;
    private final boolean filtering;

    @Internal
    public PlayerRecipeBookSettingsChangeEvent(
        @NotNull Player player, @NotNull PlayerRecipeBookSettingsChangeEvent.RecipeBookType recipeBookType, boolean open, boolean filtering
    ) {
        super(player);
        this.recipeBookType = recipeBookType;
        this.open = open;
        this.filtering = filtering;
    }

    @NotNull
    public PlayerRecipeBookSettingsChangeEvent.RecipeBookType getRecipeBookType() {
        return this.recipeBookType;
    }

    public boolean isOpen() {
        return this.open;
    }

    public boolean isFiltering() {
        return this.filtering;
    }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    public static enum RecipeBookType {
        CRAFTING,
        FURNACE,
        BLAST_FURNACE,
        SMOKER;
    }
}
