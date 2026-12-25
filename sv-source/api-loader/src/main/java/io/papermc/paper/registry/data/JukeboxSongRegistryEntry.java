package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryBuilderFactory;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.holder.RegistryHolder;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.JukeboxSong;
import org.bukkit.Sound;
import org.checkerframework.checker.index.qual.Positive;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface JukeboxSongRegistryEntry {
    @Contract(pure = true)
    RegistryHolder<Sound, SoundEventRegistryEntry> soundEvent();

    @Contract(pure = true)
    Component description();

    @Contract(pure = true)
    @Positive float lengthInSeconds();

    @Contract(pure = true)
    @Range(from = 0L, to = 15L) int comparatorOutput();

    @Experimental
    @NonExtendable
    public interface Builder extends JukeboxSongRegistryEntry, RegistryBuilder<JukeboxSong> {
        @Contract(value = "_ -> this", mutates = "this")
        JukeboxSongRegistryEntry.Builder soundEvent(TypedKey<Sound> var1);

        @Contract(value = "_ -> this", mutates = "this")
        JukeboxSongRegistryEntry.Builder soundEvent(Consumer<RegistryBuilderFactory<Sound, ? extends SoundEventRegistryEntry.Builder>> var1);

        @Contract(value = "_ -> this", mutates = "this")
        JukeboxSongRegistryEntry.Builder soundEvent(RegistryHolder<Sound, SoundEventRegistryEntry> var1);

        @Contract(value = "_ -> this", mutates = "this")
        JukeboxSongRegistryEntry.Builder description(Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        JukeboxSongRegistryEntry.Builder lengthInSeconds(@Positive float var1);

        @Contract(value = "_ -> this", mutates = "this")
        JukeboxSongRegistryEntry.Builder comparatorOutput(@Range(from = 0L, to = 15L) int var1);
    }
}
