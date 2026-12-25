package org.bukkit.attribute;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Attributable {
    @Nullable
    AttributeInstance getAttribute(@NotNull Attribute var1);

    void registerAttribute(@NotNull Attribute var1);
}
