package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;

public interface Lectern extends Directional, Powerable {
    boolean hasBook();

    void setHasBook(boolean var1);
}
