package io.papermc.paper.inventory.tooltip;

import org.jetbrains.annotations.Contract;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TooltipContext {
    @Contract("_, _ -> new")
    static TooltipContext create(boolean advanced, boolean creative) {
        return new TooltipContextImpl(advanced, creative);
    }

    @Contract("-> new")
    static TooltipContext create() {
        return new TooltipContextImpl(false, false);
    }

    boolean isAdvanced();

    boolean isCreative();

    @Contract("-> new")
    TooltipContext asAdvanced();

    @Contract("-> new")
    TooltipContext asCreative();
}
