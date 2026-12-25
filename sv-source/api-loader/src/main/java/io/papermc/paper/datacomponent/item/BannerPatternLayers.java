package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import java.util.List;
import org.bukkit.block.banner.Pattern;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface BannerPatternLayers {
    @Contract(value = "_ -> new", pure = true)
    static BannerPatternLayers bannerPatternLayers(List<Pattern> patterns) {
        return bannerPatternLayers().addAll(patterns).build();
    }

    @Contract(value = "-> new", pure = true)
    static BannerPatternLayers.Builder bannerPatternLayers() {
        return ItemComponentTypesBridge.bridge().bannerPatternLayers();
    }

    @Contract(pure = true)
    @Unmodifiable List<Pattern> patterns();

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<BannerPatternLayers> {
        @Contract(value = "_ -> this", mutates = "this")
        BannerPatternLayers.Builder add(Pattern var1);

        @Contract(value = "_ -> this", mutates = "this")
        BannerPatternLayers.Builder addAll(List<Pattern> var1);
    }
}
