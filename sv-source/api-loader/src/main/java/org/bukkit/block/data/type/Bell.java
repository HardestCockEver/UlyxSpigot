package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;
import org.jetbrains.annotations.NotNull;

public interface Bell extends Directional, Powerable {
    @NotNull
    Bell.Attachment getAttachment();

    void setAttachment(@NotNull Bell.Attachment var1);

    public static enum Attachment {
        FLOOR,
        CEILING,
        SINGLE_WALL,
        DOUBLE_WALL;
    }
}
