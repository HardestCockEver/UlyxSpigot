package io.papermc.paper.command.brigadier.argument.predicate;

import org.bukkit.block.Block;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@Experimental
@NonExtendable
public interface BlockInWorldPredicate {
    default BlockInWorldPredicate.Result testBlock(Block block) {
        return this.testBlock(block, true);
    }

    BlockInWorldPredicate.Result testBlock(Block var1, boolean var2);

    public static enum Result {
        TRUE,
        FALSE,
        UNLOADED_CHUNK;

        public boolean asBoolean() {
            return this == TRUE;
        }
    }
}
