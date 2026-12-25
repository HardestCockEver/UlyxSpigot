package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import org.bukkit.GameEvent;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface GameEventRegistryEntry {
    @Range(from = 0L, to = 2147483647L) int range();

    @Experimental
    @NonExtendable
    public interface Builder extends GameEventRegistryEntry, RegistryBuilder<GameEvent> {
        @Contract(value = "_ -> this", mutates = "this")
        GameEventRegistryEntry.Builder range(@Range(from = 0L, to = 2147483647L) int var1);
    }
}
