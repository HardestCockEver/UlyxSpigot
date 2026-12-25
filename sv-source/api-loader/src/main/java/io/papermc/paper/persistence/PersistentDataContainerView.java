package io.papermc.paper.persistence;

import java.io.IOException;
import java.util.Set;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@NonExtendable
public interface PersistentDataContainerView {
    <P, C> boolean has(NamespacedKey var1, PersistentDataType<P, C> var2);

    boolean has(NamespacedKey var1);

    <P, C> @Nullable C get(NamespacedKey var1, PersistentDataType<P, C> var2);

    <P, C> C getOrDefault(NamespacedKey var1, PersistentDataType<P, C> var2, C var3);

    Set<NamespacedKey> getKeys();

    boolean isEmpty();

    void copyTo(PersistentDataContainer var1, boolean var2);

    PersistentDataAdapterContext getAdapterContext();

    byte[] serializeToBytes() throws IOException;

    int getSize();
}
