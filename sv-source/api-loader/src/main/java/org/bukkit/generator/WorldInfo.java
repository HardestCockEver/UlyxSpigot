package org.bukkit.generator;

import io.papermc.paper.world.flag.FeatureFlagSetHolder;
import java.util.UUID;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

public interface WorldInfo extends FeatureFlagSetHolder {
    @NotNull
    String getName();

    @NotNull
    UUID getUID();

    @NotNull
    World.Environment getEnvironment();

    long getSeed();

    int getMinHeight();

    int getMaxHeight();

    @NotNull
    BiomeProvider vanillaBiomeProvider();
}
