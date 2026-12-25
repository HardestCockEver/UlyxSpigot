package org.bukkit.persistence;

import io.papermc.paper.persistence.PersistentDataContainerView;
import java.io.IOException;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

public interface PersistentDataContainer extends PersistentDataContainerView {
    <P, C> void set(@NotNull NamespacedKey var1, @NotNull PersistentDataType<P, C> var2, @NotNull C var3);

    void remove(@NotNull NamespacedKey var1);

    void readFromBytes(byte @NotNull [] var1, boolean var2) throws IOException;

    default void readFromBytes(byte @NotNull [] bytes) throws IOException {
        this.readFromBytes(bytes, true);
    }
}
