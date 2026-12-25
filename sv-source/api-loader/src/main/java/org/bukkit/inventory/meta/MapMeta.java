package org.bukkit.inventory.meta;

import org.bukkit.Color;
import org.bukkit.UndefinedNullability;
import org.bukkit.map.MapView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface MapMeta extends ItemMeta {
    boolean hasMapId();

    int getMapId();

    @Deprecated(since = "1.13.2")
    void setMapId(int var1);

    boolean hasMapView();

    @Nullable
    MapView getMapView();

    void setMapView(@UndefinedNullability("implementation defined") MapView var1);

    boolean isScaling();

    void setScaling(boolean var1);

    @Deprecated(since = "1.19.4")
    boolean hasLocationName();

    @Deprecated(since = "1.19.4")
    @Nullable
    String getLocationName();

    @Deprecated(since = "1.19.4")
    void setLocationName(@Nullable String var1);

    boolean hasColor();

    @Nullable
    Color getColor();

    void setColor(@Nullable Color var1);

    @NotNull
    MapMeta clone();
}
