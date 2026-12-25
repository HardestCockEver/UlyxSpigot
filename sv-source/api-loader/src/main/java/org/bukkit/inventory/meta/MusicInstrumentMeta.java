package org.bukkit.inventory.meta;

import org.bukkit.MusicInstrument;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface MusicInstrumentMeta extends ItemMeta {
    void setInstrument(@Nullable MusicInstrument var1);

    @Nullable
    MusicInstrument getInstrument();

    @NotNull
    MusicInstrumentMeta clone();
}
