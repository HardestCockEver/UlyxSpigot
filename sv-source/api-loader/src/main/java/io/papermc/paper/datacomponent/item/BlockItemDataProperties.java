package io.papermc.paper.datacomponent.item;

import io.papermc.paper.datacomponent.DataComponentBuilder;
import org.bukkit.block.BlockType;
import org.bukkit.block.data.BlockData;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface BlockItemDataProperties {
    @Contract(value = "-> new", pure = true)
    static BlockItemDataProperties.Builder blockItemStateProperties() {
        return ItemComponentTypesBridge.bridge().blockItemStateProperties();
    }

    @Contract(pure = true)
    BlockData createBlockData(BlockType var1);

    @Contract(pure = true)
    BlockData applyTo(BlockData var1);

    @Experimental
    @NonExtendable
    public interface Builder extends DataComponentBuilder<BlockItemDataProperties> {
    }
}
