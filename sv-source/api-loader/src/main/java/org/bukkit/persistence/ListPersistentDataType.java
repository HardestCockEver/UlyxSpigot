package org.bukkit.persistence;

import java.util.List;
import org.jetbrains.annotations.NotNull;

public interface ListPersistentDataType<P, C> extends PersistentDataType<List<P>, List<C>> {
    @NotNull
    PersistentDataType<P, C> elementType();
}
