package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryBuilderFactory;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.holder.RegistryHolder;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.MusicInstrument;
import org.bukkit.Sound;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface InstrumentRegistryEntry {
    @Contract(pure = true)
    RegistryHolder<Sound, SoundEventRegistryEntry> soundEvent();

    @Contract(pure = true)
    @Positive float duration();

    @Contract(pure = true)
    @Positive float range();

    @Contract(pure = true)
    Component description();

    @Experimental
    @NonExtendable
    public interface Builder extends InstrumentRegistryEntry, RegistryBuilder<MusicInstrument> {
        @Contract(value = "_ -> this", mutates = "this")
        InstrumentRegistryEntry.Builder soundEvent(TypedKey<Sound> var1);

        @Contract(value = "_ -> this", mutates = "this")
        InstrumentRegistryEntry.Builder soundEvent(Consumer<RegistryBuilderFactory<Sound, ? extends SoundEventRegistryEntry.Builder>> var1);

        @Contract(value = "_ -> this", mutates = "this")
        InstrumentRegistryEntry.Builder soundEvent(RegistryHolder<Sound, SoundEventRegistryEntry> var1);

        @Contract(value = "_ -> this", mutates = "this")
        InstrumentRegistryEntry.Builder duration(@Positive float var1);

        @Contract(value = "_ -> this", mutates = "this")
        InstrumentRegistryEntry.Builder range(@Positive float var1);

        @Contract(value = "_ -> this", mutates = "this")
        InstrumentRegistryEntry.Builder description(Component var1);
    }
}
