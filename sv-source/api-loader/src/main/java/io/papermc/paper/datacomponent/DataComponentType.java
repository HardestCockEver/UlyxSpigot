package io.papermc.paper.datacomponent;

import org.bukkit.Keyed;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
@NonExtendable
public interface DataComponentType extends Keyed {
    boolean isPersistent();

    @NonExtendable
    public interface NonValued extends DataComponentType {
    }

    @NonExtendable
    public interface Valued<T> extends DataComponentType {
    }
}
