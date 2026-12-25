package org.bukkit.attribute;

import java.util.Collection;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface AttributeInstance {
    @NotNull
    Attribute getAttribute();

    double getBaseValue();

    void setBaseValue(double var1);

    @NotNull
    Collection<AttributeModifier> getModifiers();

    @Nullable
    AttributeModifier getModifier(@NotNull Key var1);

    void removeModifier(@NotNull Key var1);

    @Deprecated(forRemoval = true, since = "1.21")
    @Nullable
    AttributeModifier getModifier(@NotNull UUID var1);

    @Deprecated(forRemoval = true, since = "1.21")
    void removeModifier(@NotNull UUID var1);

    void addModifier(@NotNull AttributeModifier var1);

    void addTransientModifier(@NotNull AttributeModifier var1);

    void removeModifier(@NotNull AttributeModifier var1);

    double getValue();

    double getDefaultValue();
}
