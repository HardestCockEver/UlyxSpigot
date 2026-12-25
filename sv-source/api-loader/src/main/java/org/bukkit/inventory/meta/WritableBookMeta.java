package org.bukkit.inventory.meta;

import java.util.List;
import org.jetbrains.annotations.NotNull;

public interface WritableBookMeta extends ItemMeta {
    boolean hasPages();

    @NotNull
    String getPage(int var1);

    void setPage(int var1, @NotNull String var2);

    @NotNull
    List<String> getPages();

    void setPages(@NotNull List<String> var1);

    void setPages(@NotNull String... var1);

    void addPage(@NotNull String... var1);

    int getPageCount();

    @NotNull
    WritableBookMeta clone();
}
