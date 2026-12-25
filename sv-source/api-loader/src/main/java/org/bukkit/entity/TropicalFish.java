package org.bukkit.entity;

import io.papermc.paper.entity.SchoolableFish;
import org.bukkit.DyeColor;
import org.jetbrains.annotations.NotNull;

public interface TropicalFish extends SchoolableFish {
    @NotNull
    DyeColor getPatternColor();

    void setPatternColor(@NotNull DyeColor var1);

    @NotNull
    DyeColor getBodyColor();

    void setBodyColor(@NotNull DyeColor var1);

    @NotNull
    TropicalFish.Pattern getPattern();

    void setPattern(@NotNull TropicalFish.Pattern var1);

    public static enum Pattern {
        KOB,
        SUNSTREAK,
        SNOOPER,
        DASHER,
        BRINELY,
        SPOTTY,
        FLOPPER,
        STRIPEY,
        GLITTER,
        BLOCKFISH,
        BETTY,
        CLAYFISH;
    }
}
