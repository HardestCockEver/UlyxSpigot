package io.papermc.paper.math;

import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Rotations {
    Rotations ZERO = ofDegrees(0.0, 0.0, 0.0);

    static Rotations ofDegrees(double x, double y, double z) {
        return new RotationsImpl(x, y, z);
    }

    double x();

    double y();

    double z();

    Rotations withX(double var1);

    Rotations withY(double var1);

    Rotations withZ(double var1);

    Rotations add(double var1, double var3, double var5);

    default Rotations subtract(double x, double y, double z) {
        return this.add(-x, -y, -z);
    }
}
