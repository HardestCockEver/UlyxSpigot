package org.bukkit.inventory.meta;

import java.util.Collection;
import java.util.List;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.inventory.Book.Builder;
import net.kyori.adventure.text.Component;
import net.md_5.bungee.api.chat.BaseComponent;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface BookMeta extends WritableBookMeta, Book {
    boolean hasTitle();

    @Nullable
    String getTitle();

    boolean setTitle(@Nullable String var1);

    boolean hasAuthor();

    @Nullable
    String getAuthor();

    void setAuthor(@Nullable String var1);

    boolean hasGeneration();

    @Nullable
    BookMeta.Generation getGeneration();

    void setGeneration(@Nullable BookMeta.Generation var1);

    @NotNull
    BookMeta clone();

    @Deprecated
    @NotNull
    @Override
    String getPage(int var1);

    @Deprecated
    @Override
    void setPage(int var1, @NotNull String var2);

    @Deprecated
    @NotNull
    @Override
    List<String> getPages();

    @Deprecated
    @Override
    void setPages(@NotNull List<String> var1);

    @Deprecated
    @Override
    void setPages(@NotNull String... var1);

    @Deprecated
    @Override
    void addPage(@NotNull String... var1);

    @Nullable Component title();

    @Contract(value = "_ -> this", pure = false)
    @NotNull
    BookMeta title(@Nullable Component var1);

    @Nullable Component author();

    @Contract(value = "_ -> this", pure = false)
    @NotNull
    BookMeta author(@Nullable Component var1);

    @NotNull Component page(int var1);

    void page(int var1, @NotNull Component var2);

    void addPages(@NotNull Component @NotNull ... var1);

    @Deprecated(forRemoval = true, since = "1.21.11")
    @NotNull
    BookMeta.BookMetaBuilder toBuilder();

    @NotNull
    BookMeta.Spigot spigot();

    @Deprecated(forRemoval = true, since = "1.21.11")
    public interface BookMetaBuilder extends Builder {
        @Deprecated(forRemoval = true, since = "1.21.11")
        @NotNull
        BookMeta.BookMetaBuilder title(@Nullable Component var1);

        @Deprecated(forRemoval = true, since = "1.21.11")
        @NotNull
        BookMeta.BookMetaBuilder author(@Nullable Component var1);

        @Deprecated(forRemoval = true, since = "1.21.11")
        @NotNull
        BookMeta.BookMetaBuilder addPage(@NotNull Component var1);

        @Deprecated(forRemoval = true, since = "1.21.11")
        @NotNull
        BookMeta.BookMetaBuilder pages(@NotNull Component @NotNull ... var1);

        @Deprecated(forRemoval = true, since = "1.21.11")
        @NotNull
        BookMeta.BookMetaBuilder pages(@NotNull Collection<Component> var1);

        @Deprecated(forRemoval = true, since = "1.21.11")
        @NotNull
        BookMeta build();
    }

    public static enum Generation {
        ORIGINAL,
        COPY_OF_ORIGINAL,
        COPY_OF_COPY,
        TATTERED;
    }

    public static class Spigot {
        @Deprecated
        @NotNull
        public BaseComponent[] getPage(int page) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void setPage(int page, @Nullable BaseComponent... data) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        @NotNull
        public List<BaseComponent[]> getPages() {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void setPages(@NotNull List<BaseComponent[]> pages) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void setPages(@NotNull BaseComponent[]... pages) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void addPage(@NotNull BaseComponent[]... pages) {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
