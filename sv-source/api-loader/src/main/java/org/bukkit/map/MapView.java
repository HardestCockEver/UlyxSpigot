package org.bukkit.map;

import java.util.List;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public interface MapView {
    int getId();

    boolean isVirtual();

    @NotNull
    MapView.Scale getScale();

    void setScale(@NotNull MapView.Scale var1);

    int getCenterX();

    int getCenterZ();

    void setCenterX(int var1);

    void setCenterZ(int var1);

    @Nullable
    World getWorld();

    void setWorld(@NotNull World var1);

    @NotNull
    List<MapRenderer> getRenderers();

    void addRenderer(@NotNull MapRenderer var1);

    boolean removeRenderer(@Nullable MapRenderer var1);

    boolean isTrackingPosition();

    void setTrackingPosition(boolean var1);

    boolean isUnlimitedTracking();

    void setUnlimitedTracking(boolean var1);

    boolean isLocked();

    void setLocked(boolean var1);

    public static enum Scale {
        CLOSEST(0),
        CLOSE(1),
        NORMAL(2),
        FAR(3),
        FARTHEST(4);

        private byte value;

        private Scale(int value) {
            this.value = (byte)value;
        }

        @Internal
        @Nullable
        public static MapView.Scale valueOf(byte value) {
            switch (value) {
                case 0:
                    return CLOSEST;
                case 1:
                    return CLOSE;
                case 2:
                    return NORMAL;
                case 3:
                    return FAR;
                case 4:
                    return FARTHEST;
                default:
                    return null;
            }
        }

        @Internal
        public byte getValue() {
            return this.value;
        }
    }
}
