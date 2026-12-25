package org.bukkit.metadata;

import java.util.List;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

@Deprecated
public interface MetadataStore<T> {
    void setMetadata(@NotNull T var1, @NotNull String var2, @NotNull MetadataValue var3);

    @NotNull
    List<MetadataValue> getMetadata(@NotNull T var1, @NotNull String var2);

    boolean hasMetadata(@NotNull T var1, @NotNull String var2);

    void removeMetadata(@NotNull T var1, @NotNull String var2, @NotNull Plugin var3);

    void invalidateAll(@NotNull Plugin var1);
}
