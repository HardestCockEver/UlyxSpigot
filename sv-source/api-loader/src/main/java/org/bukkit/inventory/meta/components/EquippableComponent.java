package org.bukkit.inventory.meta.components;

import java.util.Collection;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface EquippableComponent extends ConfigurationSerializable {
    @NotNull
    EquipmentSlot getSlot();

    void setSlot(@NotNull EquipmentSlot var1);

    @NotNull
    Sound getEquipSound();

    void setEquipSound(@Nullable Sound var1);

    @Nullable
    NamespacedKey getModel();

    void setModel(@Nullable NamespacedKey var1);

    @Nullable
    NamespacedKey getCameraOverlay();

    void setCameraOverlay(@Nullable NamespacedKey var1);

    @Nullable
    Collection<EntityType> getAllowedEntities();

    void setAllowedEntities(@Nullable EntityType var1);

    void setAllowedEntities(@Nullable Collection<EntityType> var1);

    void setAllowedEntities(@Nullable Tag<EntityType> var1);

    boolean isDispensable();

    void setDispensable(boolean var1);

    boolean isSwappable();

    void setSwappable(boolean var1);

    boolean isDamageOnHurt();

    void setDamageOnHurt(boolean var1);

    boolean isEquipOnInteract();

    void setEquipOnInteract(boolean var1);
}
