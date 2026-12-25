package org.bukkit;

import com.google.common.base.Preconditions;
import java.util.List;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.util.Index;
import org.intellij.lang.annotations.Subst;
import org.jetbrains.annotations.ApiStatus.Experimental;

public interface FeatureFlag extends Keyed {
    @Experimental
    FeatureFlag MINECART_IMPROVEMENTS = create("minecart_improvements");
    @Experimental
    FeatureFlag REDSTONE_EXPERIMENTS = create("redstone_experiments");
    @Experimental
    FeatureFlag TRADE_REBALANCE = create("trade_rebalance");
    FeatureFlag VANILLA = create("vanilla");
    @Deprecated(since = "1.20")
    FeatureFlag UPDATE_1_20 = deprecated("update_1_20");
    @Deprecated(since = "1.21")
    FeatureFlag UPDATE_121 = deprecated("update_1_21");
    @Deprecated(since = "1.21.2")
    FeatureFlag BUNDLE = deprecated("bundle");
    @Deprecated(since = "1.21.4")
    FeatureFlag WINTER_DROP = deprecated("winter_drop");
    Index<Key, FeatureFlag> ALL_FLAGS = Index.create(Keyed::key, List.copyOf(FeatureFlagImpl.ALL_FLAGS));

    private static FeatureFlag create(@Subst("vanilla") String name) {
        FeatureFlag flag = new FeatureFlagImpl(NamespacedKey.minecraft(name));
        Preconditions.checkState(FeatureFlagImpl.ALL_FLAGS.add(flag), "Tried to add duplicate feature flag: " + name);
        return flag;
    }

    private static FeatureFlag deprecated(@Subst("vanilla") String name) {
        return new FeatureFlagImpl.Deprecated(NamespacedKey.minecraft(name));
    }
}
