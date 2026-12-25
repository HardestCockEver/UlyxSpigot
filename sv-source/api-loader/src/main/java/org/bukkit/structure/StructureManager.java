package org.bukkit.structure;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface StructureManager {
    @NotNull
    Map<NamespacedKey, Structure> getStructures();

    @Nullable
    Structure getStructure(@NotNull NamespacedKey var1);

    @Nullable
    Structure registerStructure(@NotNull NamespacedKey var1, @NotNull Structure var2);

    @Nullable
    Structure unregisterStructure(@NotNull NamespacedKey var1);

    @Nullable
    Structure loadStructure(@NotNull NamespacedKey var1, boolean var2);

    @Nullable
    Structure loadStructure(@NotNull NamespacedKey var1);

    void saveStructure(@NotNull NamespacedKey var1);

    void saveStructure(@NotNull NamespacedKey var1, @NotNull Structure var2) throws IOException;

    void deleteStructure(@NotNull NamespacedKey var1) throws IOException;

    void deleteStructure(@NotNull NamespacedKey var1, boolean var2) throws IOException;

    @NotNull
    File getStructureFile(@NotNull NamespacedKey var1);

    @NotNull
    Structure loadStructure(@NotNull File var1) throws IOException;

    @NotNull
    Structure loadStructure(@NotNull InputStream var1) throws IOException;

    void saveStructure(@NotNull File var1, @NotNull Structure var2) throws IOException;

    void saveStructure(@NotNull OutputStream var1, @NotNull Structure var2) throws IOException;

    @NotNull
    Structure createStructure();

    @NotNull
    Structure copy(@NotNull Structure var1);
}
