package org.bukkit.metadata;

import java.util.List;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

@Deprecated
public interface Metadatable {
    void setMetadata(@NotNull String var1, @NotNull MetadataValue var2);

    @NotNull
    List<MetadataValue> getMetadata(@NotNull String var1);

    boolean hasMetadata(@NotNull String var1);

    void removeMetadata(@NotNull String var1, @NotNull Plugin var2);
}
