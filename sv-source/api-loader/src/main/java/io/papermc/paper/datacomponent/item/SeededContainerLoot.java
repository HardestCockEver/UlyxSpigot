package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface SeededContainerLoot {
    @Contract(value = "_, _ -> new", pure = true)
    static SeededContainerLoot seededContainerLoot(Key lootTableKey, long seed) {
        return seededContainerLoot(lootTableKey).seed(seed).build();
    }

    @Contract(value = "_ -> new", pure = true)
    static SeededContainerLoot.Builder seededContainerLoot(Key lootTableKey) {
        return ItemComponentTypesBridge.bridge().seededContainerLoot(lootTableKey);
    }

    @Contract(pure = true)
    Key lootTable();

    @Contract(pure = true)
    long seed();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<SeededContainerLoot> {
        @Contract(value = "_ -> this", mutates = "this")
        SeededContainerLoot.Builder lootTable(Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        SeededContainerLoot.Builder seed(long var1);
    }
}
