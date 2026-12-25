package org.bukkit.entity;

import com.google.common.base.Preconditions;
import org.bukkit.Color;
import org.bukkit.util.Transformation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public interface Display extends Entity {
    @NotNull
    Transformation getTransformation();

    void setTransformation(@NotNull Transformation var1);

    void setTransformationMatrix(@NotNull Matrix4f var1);

    int getInterpolationDuration();

    void setInterpolationDuration(int var1);

    int getTeleportDuration();

    void setTeleportDuration(int var1);

    float getViewRange();

    void setViewRange(float var1);

    float getShadowRadius();

    void setShadowRadius(float var1);

    float getShadowStrength();

    void setShadowStrength(float var1);

    float getDisplayWidth();

    void setDisplayWidth(float var1);

    float getDisplayHeight();

    void setDisplayHeight(float var1);

    int getInterpolationDelay();

    void setInterpolationDelay(int var1);

    @NotNull
    Display.Billboard getBillboard();

    void setBillboard(@NotNull Display.Billboard var1);

    @Nullable
    Color getGlowColorOverride();

    void setGlowColorOverride(@Nullable Color var1);

    @Nullable
    Display.Brightness getBrightness();

    void setBrightness(@Nullable Display.Brightness var1);

    public static enum Billboard {
        FIXED,
        VERTICAL,
        HORIZONTAL,
        CENTER;
    }

    public static class Brightness {
        private final int blockLight;
        private final int skyLight;

        public Brightness(int blockLight, int skyLight) {
            Preconditions.checkArgument(0 <= blockLight && blockLight <= 15, "Block brightness out of range: %s", blockLight);
            Preconditions.checkArgument(0 <= skyLight && skyLight <= 15, "Sky brightness out of range: %s", skyLight);
            this.blockLight = blockLight;
            this.skyLight = skyLight;
        }

        public int getBlockLight() {
            return this.blockLight;
        }

        public int getSkyLight() {
            return this.skyLight;
        }

        @Override
        public int hashCode() {
            int hash = 7;
            hash = 47 * hash + this.blockLight;
            return 47 * hash + this.skyLight;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            } else if (obj == null) {
                return false;
            } else if (this.getClass() != obj.getClass()) {
                return false;
            } else {
                Display.Brightness other = (Display.Brightness)obj;
                return this.blockLight != other.blockLight ? false : this.skyLight == other.skyLight;
            }
        }

        @Override
        public String toString() {
            return "Brightness{blockLight=" + this.blockLight + ", skyLight=" + this.skyLight + "}";
        }
    }
}
