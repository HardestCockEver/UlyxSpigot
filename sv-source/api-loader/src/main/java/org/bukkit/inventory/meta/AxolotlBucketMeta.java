package org.bukkit.inventory.meta;

import org.bukkit.entity.Axolotl;
import org.jetbrains.annotations.NotNull;

public interface AxolotlBucketMeta extends ItemMeta {
    @NotNull
    Axolotl.Variant getVariant();

    void setVariant(@NotNull Axolotl.Variant var1);

    boolean hasVariant();

    @NotNull
    AxolotlBucketMeta clone();
}
