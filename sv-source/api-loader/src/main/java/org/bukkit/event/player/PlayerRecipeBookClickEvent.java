package org.bukkit.event.player;

import com.google.common.base.Preconditions;
import org.bukkit.Warning;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.CraftingRecipe;
import org.bukkit.inventory.Recipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Internal;

@Deprecated(forRemoval = true)
@Warning
public class PlayerRecipeBookClickEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Recipe originalRecipe;
    private Recipe recipe;
    private boolean shiftClick;

    @Internal
    public PlayerRecipeBookClickEvent(@NotNull Player player, @NotNull Recipe recipe, boolean shiftClick) {
        super(player);
        this.originalRecipe = recipe;
        this.recipe = recipe;
        this.shiftClick = shiftClick;
    }

    @NotNull
    public Recipe getOriginalRecipe() {
        return this.originalRecipe;
    }

    @NotNull
    public Recipe getRecipe() {
        return this.recipe;
    }

    public void setRecipe(@NotNull Recipe recipe) {
        Preconditions.checkArgument(recipe != null, "recipe cannot be null");
        if (this.originalRecipe instanceof CraftingRecipe) {
            Preconditions.checkArgument(recipe instanceof CraftingRecipe, "provided recipe must be a crafting recipe");
        } else {
            Preconditions.checkArgument(this.originalRecipe.getClass() == recipe.getClass(), "provided recipe must be of the same type as original recipe");
        }

        this.recipe = recipe;
    }

    public boolean isShiftClick() {
        return this.shiftClick;
    }

    public void setShiftClick(boolean shiftClick) {
        this.shiftClick = shiftClick;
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
}
