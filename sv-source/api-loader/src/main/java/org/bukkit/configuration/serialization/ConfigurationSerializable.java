package org.bukkit.configuration.serialization;

import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;

public interface ConfigurationSerializable {
    @NotNull
    @OverrideOnly
    Map<String, Object> serialize();
}
