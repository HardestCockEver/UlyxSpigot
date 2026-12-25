package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;

public interface Parrot extends Tameable, Sittable {
    @NotNull
    Parrot.Variant getVariant();

    void setVariant(@NotNull Parrot.Variant var1);

    boolean isDancing();

    public static enum Variant {
        RED,
        BLUE,
        GREEN,
        CYAN,
        GRAY;
    }
}
