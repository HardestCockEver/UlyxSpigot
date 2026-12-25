package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import net.kyori.adventure.key.Key;
import org.bukkit.Sound;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@Experimental
@NonExtendable
public interface SoundEventRegistryEntry {
    @Contract(pure = true)
    Key location();

    @Contract(pure = true)
    @Nullable Float fixedRange();

    @Experimental
    @NonExtendable
    public interface Builder extends SoundEventRegistryEntry, RegistryBuilder<Sound> {
        @Contract(value = "_ -> this", mutates = "this")
        SoundEventRegistryEntry.Builder location(Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        SoundEventRegistryEntry.Builder fixedRange(@Nullable Float var1);
    }
}
