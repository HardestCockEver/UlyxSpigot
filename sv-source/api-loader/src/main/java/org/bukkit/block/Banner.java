package org.bukkit.block;

import java.util.List;
import org.bukkit.DyeColor;
import org.bukkit.Nameable;
import org.bukkit.block.banner.Pattern;
import org.jetbrains.annotations.NotNull;

public interface Banner extends TileState, Nameable {
    @NotNull
    DyeColor getBaseColor();

    void setBaseColor(@NotNull DyeColor var1);

    @NotNull
    List<Pattern> getPatterns();

    void setPatterns(@NotNull List<Pattern> var1);

    void addPattern(@NotNull Pattern var1);

    @NotNull
    Pattern getPattern(int var1);

    @NotNull
    Pattern removePattern(int var1);

    void setPattern(int var1, @NotNull Pattern var2);

    int numberOfPatterns();
}
