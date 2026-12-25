package io.papermc.paper.math;

import org.jspecify.annotations.NullMarked;

@NullMarked
record RotationsImpl(double x, double y, double z) implements Rotations {
    public RotationsImpl withX(double x) {
        return new RotationsImpl(x, this.y, this.z);
    }

    public RotationsImpl withY(double y) {
        return new RotationsImpl(this.x, y, this.z);
    }

    public RotationsImpl withZ(double z) {
        return new RotationsImpl(this.x, this.y, z);
    }

    public RotationsImpl add(double x, double y, double z) {
        return new RotationsImpl(this.x + x, this.y + y, this.z + z);
    }
}
