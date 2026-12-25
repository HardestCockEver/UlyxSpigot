package io.papermc.paper.world.flag;

import java.util.Set;
import org.bukkit.FeatureFlag;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface FeatureDependant {
    default @Unmodifiable Set<FeatureFlag> requiredFeatures() {
        return FeatureFlagProvider.provider().requiredFeatures(this);
    }
}
