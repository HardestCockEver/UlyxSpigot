package org.bukkit.map;

import java.awt.Color;
import java.awt.Image;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface MapCanvas {
    @NotNull
    MapView getMapView();

    @NotNull
    MapCursorCollection getCursors();

    void setCursors(@NotNull MapCursorCollection var1);

    void setPixelColor(int var1, int var2, @Nullable Color var3);

    @Nullable
    Color getPixelColor(int var1, int var2);

    @NotNull
    Color getBasePixelColor(int var1, int var2);

    @Deprecated(since = "1.20.5")
    void setPixel(int var1, int var2, byte var3);

    @Deprecated(since = "1.19", forRemoval = true)
    byte getPixel(int var1, int var2);

    @Deprecated(since = "1.19", forRemoval = true)
    byte getBasePixel(int var1, int var2);

    void drawImage(int var1, int var2, @NotNull Image var3);

    void drawText(int var1, int var2, @NotNull MapFont var3, @NotNull String var4);
}
