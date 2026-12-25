package org.bukkit.block.data.type;

import org.bukkit.Instrument;
import org.bukkit.Note;
import org.bukkit.block.data.Powerable;
import org.jetbrains.annotations.NotNull;

public interface NoteBlock extends Powerable {
    @NotNull
    Instrument getInstrument();

    void setInstrument(@NotNull Instrument var1);

    @NotNull
    Note getNote();

    void setNote(@NotNull Note var1);
}
