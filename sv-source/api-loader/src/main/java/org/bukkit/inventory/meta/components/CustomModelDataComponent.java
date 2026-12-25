package org.bukkit.inventory.meta.components;

import java.util.List;
import org.bukkit.Color;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface CustomModelDataComponent extends ConfigurationSerializable {
    @NotNull
    List<Float> getFloats();

    void setFloats(@NotNull List<Float> var1);

    @NotNull
    List<Boolean> getFlags();

    void setFlags(@NotNull List<Boolean> var1);

    @NotNull
    List<String> getStrings();

    void setStrings(@NotNull List<String> var1);

    @NotNull
    List<Color> getColors();

    void setColors(@NotNull List<Color> var1);
}
