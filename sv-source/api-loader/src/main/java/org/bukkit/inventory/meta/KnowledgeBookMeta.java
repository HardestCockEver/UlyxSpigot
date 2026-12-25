package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public interface KnowledgeBookMeta extends ItemMeta {
    boolean hasRecipes();

    @NotNull
    List<NamespacedKey> getRecipes();

    void setRecipes(@NotNull List<NamespacedKey> var1);

    void addRecipe(@NotNull NamespacedKey... var1);

    @NotNull
    KnowledgeBookMeta clone();
}
