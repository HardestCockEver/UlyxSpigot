package org.bukkit.inventory.meta;

import org.bukkit.FireworkEffect;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface FireworkEffectMeta extends ItemMeta {
    void setEffect(@Nullable FireworkEffect var1);

    boolean hasEffect();

    @Nullable
    FireworkEffect getEffect();

    @NotNull
    FireworkEffectMeta clone();
}
