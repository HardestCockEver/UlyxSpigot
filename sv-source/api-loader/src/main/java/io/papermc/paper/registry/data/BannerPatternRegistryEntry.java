package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import net.kyori.adventure.key.Key;
import org.bukkit.block.banner.PatternType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface BannerPatternRegistryEntry {
    Key assetId();

    String translationKey();

    @Experimental
    @NonExtendable
    public interface Builder extends BannerPatternRegistryEntry, RegistryBuilder<PatternType> {
        @Contract(value = "_ -> this", mutates = "this")
        BannerPatternRegistryEntry.Builder assetId(Key var1);

        @Contract(value = "_ -> this", mutates = "this")
        BannerPatternRegistryEntry.Builder translationKey(String var1);
    }
}
