package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Art;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Range;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@Experimental
@NonExtendable
public interface PaintingVariantRegistryEntry {
    @Range(from = 1L, to = 16L) int width();

    @Range(from = 1L, to = 16L) int height();

    @Nullable Component title();

    @Nullable Component author();

    Key assetId();

    @Experimental
    @NonExtendable
    public interface Builder extends PaintingVariantRegistryEntry, RegistryBuilder<Art> {
        @Contract(value = "_ -> this", mutates = "this")
        PaintingVariantRegistryEntry.Builder width(@Range(from = 1L, to = 16L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        PaintingVariantRegistryEntry.Builder height(@Range(from = 1L, to = 16L) int var1);

        @Contract(value = "_ -> this", mutates = "this")
        PaintingVariantRegistryEntry.Builder title(@Nullable Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        PaintingVariantRegistryEntry.Builder author(@Nullable Component var1);

        @Contract(value = "_ -> this", mutates = "this")
        PaintingVariantRegistryEntry.Builder assetId(Key var1);
    }
}
