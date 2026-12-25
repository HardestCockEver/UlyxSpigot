package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class ExtendedRails extends Rails {
    public ExtendedRails(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public ExtendedRails(Material type, byte data) {
        super(type, data);
    }

    @Override
    public boolean isCurve() {
        return false;
    }

    @Deprecated(since = "1.6.2")
    @Override
    protected byte getConvertedData() {
        return (byte)(this.getData() & 7);
    }

    @Override
    public void setDirection(BlockFace face, boolean isOnSlope) {
        boolean extraBitSet = (this.getData() & 8) == 8;
        if (face != BlockFace.WEST && face != BlockFace.EAST && face != BlockFace.NORTH && face != BlockFace.SOUTH) {
            throw new IllegalArgumentException("Detector rails and powered rails cannot be set on a curve!");
        } else {
            super.setDirection(face, isOnSlope);
            this.setData((byte)(extraBitSet ? this.getData() | 8 : this.getData() & -9));
        }
    }

    public ExtendedRails clone() {
        return (ExtendedRails)super.clone();
    }
}
