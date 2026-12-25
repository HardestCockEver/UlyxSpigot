package io.papermc.paper.scoreboard.numbers;

import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.StyleBuilderApplicable;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface StyledFormat extends NumberFormat, StyleBuilderApplicable {
    Style style();
}
