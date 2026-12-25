package org.bukkit.entity;

import io.papermc.paper.entity.SchoolableFish;
import org.jetbrains.annotations.NotNull;

public interface Salmon extends SchoolableFish {
    @NotNull
    Salmon.Variant getVariant();

    void setVariant(@NotNull Salmon.Variant var1);

    public static enum Variant {
        SMALL,
        MEDIUM,
        LARGE;
    }
}
