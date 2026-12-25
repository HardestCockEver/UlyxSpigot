package org.bukkit;

import java.util.HashSet;
import java.util.Set;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Internal
record FeatureFlagImpl(NamespacedKey key) implements FeatureFlag {
    static final Set<FeatureFlag> ALL_FLAGS = new HashSet<>();

    @Override
    public NamespacedKey getKey() {
        return this.key;
    }

    @Internal
    record Deprecated(NamespacedKey key) implements FeatureFlag {
        @Override
        public NamespacedKey getKey() {
            return this.key;
        }
    }
}
