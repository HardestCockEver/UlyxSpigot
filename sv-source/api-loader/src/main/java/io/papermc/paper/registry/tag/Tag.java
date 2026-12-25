package io.papermc.paper.registry.tag;

import io.papermc.paper.registry.set.RegistryKeySet;
import org.bukkit.Keyed;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Experimental
public interface Tag<T extends Keyed> extends RegistryKeySet<T> {
    TagKey<T> tagKey();
}
