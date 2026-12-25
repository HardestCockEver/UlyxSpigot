package io.papermc.paper.block;

import io.papermc.paper.registry.set.RegistryKeySet;
import org.bukkit.block.BlockType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
@NonExtendable
public interface BlockPredicate {
    static BlockPredicate.Builder predicate() {
        class BuilderImpl implements BlockPredicate.Builder {
            private @Nullable RegistryKeySet<BlockType> blocks;

            @Override
            public BlockPredicate.Builder blocks(@Nullable RegistryKeySet<BlockType> blocks) {
                this.blocks = blocks;
                return this;
            }

            @Override
            public BlockPredicate build() {
                return new BlockPredicateImpl(this.blocks);
            }
        }

        return new BuilderImpl();

        record BlockPredicateImpl(@Nullable RegistryKeySet<BlockType> blocks) implements BlockPredicate {
        }

    }

    @Nullable RegistryKeySet<BlockType> blocks();

    @Experimental
    @NonExtendable
    public interface Builder {
        @Contract(value = "_ -> this", mutates = "this")
        BlockPredicate.Builder blocks(@Nullable RegistryKeySet<BlockType> var1);

        BlockPredicate build();
    }
}
