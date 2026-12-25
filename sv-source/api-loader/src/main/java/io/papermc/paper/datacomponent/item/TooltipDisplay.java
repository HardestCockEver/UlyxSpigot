package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import io.papermc.paper.datacomponent.DataComponentType;
import java.util.Set;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface TooltipDisplay {
    @Contract(value = "-> new", pure = true)
    static TooltipDisplay.Builder tooltipDisplay() {
        return ItemComponentTypesBridge.bridge().tooltipDisplay();
    }

    boolean hideTooltip();

    Set<DataComponentType> hiddenComponents();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<TooltipDisplay> {
        @Contract(value = "_ -> this", mutates = "this")
        TooltipDisplay.Builder hideTooltip(boolean var1);

        @Contract(value = "_ -> this", mutates = "this")
        TooltipDisplay.Builder addHiddenComponents(DataComponentType... var1);

        @Contract(value = "_ -> this", mutates = "this")
        TooltipDisplay.Builder hiddenComponents(Set<DataComponentType> var1);
    }
}
