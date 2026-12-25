package io.papermc.paper.math;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Rotation {
    static Rotation rotation(float yaw, float pitch) {
        return new RotationImpl(yaw, pitch);
    }

    float pitch();

    float yaw();
}
