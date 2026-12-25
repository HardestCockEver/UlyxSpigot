package io.papermc.paper.datapack;

import java.util.Set;
import net.kyori.adventure.text.Component;
import org.bukkit.FeatureFlag;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Unmodifiable;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;

@NullMarked
@NonExtendable
public interface DiscoveredDatapack {
    @Contract(pure = true)
    String getName();

    Component getTitle();

    Component getDescription();

    boolean isRequired();

    Datapack.Compatibility getCompatibility();

    @Unmodifiable Set<FeatureFlag> getRequiredFeatures();

    DatapackSource getSource();
}
