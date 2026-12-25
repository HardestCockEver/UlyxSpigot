package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.bukkit.JukeboxSong;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface JukeboxPlayable {
    @Contract(value = "_ -> new", pure = true)
    static JukeboxPlayable.Builder jukeboxPlayable(JukeboxSong song) {
        return ItemComponentTypesBridge.bridge().jukeboxPlayable(song);
    }

    @Contract(pure = true)
    JukeboxSong jukeboxSong();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<JukeboxPlayable> {
        @Contract(value = "_ -> this", mutates = "this")
        JukeboxPlayable.Builder jukeboxSong(JukeboxSong var1);
    }
}
