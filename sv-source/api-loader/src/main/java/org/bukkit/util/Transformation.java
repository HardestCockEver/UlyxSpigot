package org.bukkit.util;

import com.google.common.base.Preconditions;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class Transformation {
    @NotNull
    private final Vector3f translation;
    @NotNull
    private final Quaternionf leftRotation;
    @NotNull
    private final Vector3f scale;
    @NotNull
    private final Quaternionf rightRotation;

    public Transformation(@NotNull Vector3f translation, @NotNull AxisAngle4f leftRotation, @NotNull Vector3f scale, @NotNull AxisAngle4f rightRotation) {
        Preconditions.checkArgument(translation != null, "translation cannot be null");
        Preconditions.checkArgument(leftRotation != null, "leftRotation cannot be null");
        Preconditions.checkArgument(scale != null, "scale cannot be null");
        Preconditions.checkArgument(rightRotation != null, "rightRotation cannot be null");
        this.translation = new Vector3f(translation);
        this.leftRotation = new Quaternionf(leftRotation);
        this.scale = new Vector3f(scale);
        this.rightRotation = new Quaternionf(rightRotation);
    }

    public Transformation(@NotNull Vector3f translation, @NotNull Quaternionf leftRotation, @NotNull Vector3f scale, @NotNull Quaternionf rightRotation) {
        Preconditions.checkArgument(translation != null, "translation cannot be null");
        Preconditions.checkArgument(leftRotation != null, "leftRotation cannot be null");
        Preconditions.checkArgument(scale != null, "scale cannot be null");
        Preconditions.checkArgument(rightRotation != null, "rightRotation cannot be null");
        this.translation = new Vector3f(translation);
        this.leftRotation = new Quaternionf(leftRotation);
        this.scale = new Vector3f(scale);
        this.rightRotation = new Quaternionf(rightRotation);
    }

    @NotNull
    public Vector3f getTranslation() {
        return this.translation;
    }

    @NotNull
    public Quaternionf getLeftRotation() {
        return this.leftRotation;
    }

    @NotNull
    public Vector3f getScale() {
        return this.scale;
    }

    @NotNull
    public Quaternionf getRightRotation() {
        return this.rightRotation;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 11 * hash + Objects.hashCode(this.translation);
        hash = 11 * hash + Objects.hashCode(this.leftRotation);
        hash = 11 * hash + Objects.hashCode(this.scale);
        return 11 * hash + Objects.hashCode(this.rightRotation);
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
            Transformation other = (Transformation)obj;
            if (!Objects.equals(this.translation, other.translation)) {
                return false;
            } else if (!Objects.equals(this.leftRotation, other.leftRotation)) {
                return false;
            } else {
                return !Objects.equals(this.scale, other.scale) ? false : Objects.equals(this.rightRotation, other.rightRotation);
            }
        }
    }

    @Override
    public String toString() {
        return "Transformation{translation="
            + this.translation
            + ", leftRotation="
            + this.leftRotation
            + ", scale="
            + this.scale
            + ", rightRotation="
            + this.rightRotation
            + "}";
    }
}
