package org.bukkit.inventory.meta.components;

import org.bukkit.NamespacedKey;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface UseCooldownComponent extends ConfigurationSerializable {
    float getCooldownSeconds();

    void setCooldownSeconds(float var1);

    @Nullable
    NamespacedKey getCooldownGroup();

    void setCooldownGroup(@Nullable NamespacedKey var1);
}
