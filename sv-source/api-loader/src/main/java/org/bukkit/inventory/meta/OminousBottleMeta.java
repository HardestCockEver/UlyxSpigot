package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;

public interface OminousBottleMeta extends ItemMeta {
    boolean hasAmplifier();

    int getAmplifier();

    void setAmplifier(int var1);

    @NotNull
    OminousBottleMeta clone();
}
