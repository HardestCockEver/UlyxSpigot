package org.bukkit.inventory.meta;

import java.util.List;
import org.bukkit.FireworkEffect;
import org.jetbrains.annotations.NotNull;

public interface FireworkMeta extends ItemMeta {
    void addEffect(@NotNull FireworkEffect var1) throws IllegalArgumentException;

    void addEffects(@NotNull FireworkEffect... var1) throws IllegalArgumentException;

    void addEffects(@NotNull Iterable<FireworkEffect> var1) throws IllegalArgumentException;

    @NotNull
    List<FireworkEffect> getEffects();

    int getEffectsSize();

    void removeEffect(int var1) throws IndexOutOfBoundsException;

    void clearEffects();

    boolean hasEffects();

    boolean hasPower();

    int getPower();

    void setPower(int var1) throws IllegalArgumentException;

    @NotNull
    FireworkMeta clone();
}
