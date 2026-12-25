package org.bukkit.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Fox extends Animals, Sittable {
    @NotNull
    Fox.Type getFoxType();

    void setFoxType(@NotNull Fox.Type var1);

    boolean isCrouching();

    void setCrouching(boolean var1);

    void setSleeping(boolean var1);

    @Nullable
    AnimalTamer getFirstTrustedPlayer();

    void setFirstTrustedPlayer(@Nullable AnimalTamer var1);

    @Nullable
    AnimalTamer getSecondTrustedPlayer();

    void setSecondTrustedPlayer(@Nullable AnimalTamer var1);

    boolean isFaceplanted();

    void setInterested(boolean var1);

    boolean isInterested();

    void setLeaping(boolean var1);

    boolean isLeaping();

    void setDefending(boolean var1);

    boolean isDefending();

    void setFaceplanted(boolean var1);

    public static enum Type {
        RED,
        SNOW;
    }
}
