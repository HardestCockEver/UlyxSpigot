package io.papermc.paper.datacomponent.item;

import io.papermc.paper.block.BlockPredicate;
import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface ItemAdventurePredicate {
    @Contract(value = "_ -> new", pure = true)
    static ItemAdventurePredicate itemAdventurePredicate(List<BlockPredicate> predicates) {
        return itemAdventurePredicate().addPredicates(predicates).build();
    }

    @Contract(value = "-> new", pure = true)
    static ItemAdventurePredicate.Builder itemAdventurePredicate() {
        return ItemComponentTypesBridge.bridge().itemAdventurePredicate();
    }

    @Contract(pure = true)
    @Unmodifiable List<BlockPredicate> predicates();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<ItemAdventurePredicate> {
        @Contract(value = "_ -> this", mutates = "this")
        ItemAdventurePredicate.Builder addPredicate(BlockPredicate var1);

        @Contract(value = "_ -> this", mutates = "this")
        ItemAdventurePredicate.Builder addPredicates(List<BlockPredicate> var1);
    }
}
