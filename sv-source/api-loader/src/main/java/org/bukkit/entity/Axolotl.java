package org.bukkit.entity;

import io.papermc.paper.entity.Bucketable;
import org.jetbrains.annotations.NotNull;

public interface Axolotl extends Animals, Bucketable {
    boolean isPlayingDead();

    void setPlayingDead(boolean var1);

    @NotNull
    Axolotl.Variant getVariant();

    void setVariant(@NotNull Axolotl.Variant var1);

    public static enum Variant {
        LUCY,
        WILD,
        GOLD,
        CYAN,
        BLUE;
    }
}
