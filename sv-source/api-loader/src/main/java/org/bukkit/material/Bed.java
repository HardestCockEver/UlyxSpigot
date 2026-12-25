package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(forRemoval = true, since = "1.13")
public class Bed extends MaterialData implements Directional {
    public Bed() {
        super(Material.LEGACY_BED_BLOCK);
    }

    public Bed(BlockFace direction) {
        this();
        this.setFacingDirection(direction);
    }

    public Bed(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Bed(Material type, byte data) {
        super(type, data);
    }

    public boolean isHeadOfBed() {
        return (this.getData() & 8) == 8;
    }

    public void setHeadOfBed(boolean isHeadOfBed) {
        this.setData((byte)(isHeadOfBed ? this.getData() | 8 : this.getData() & -9));
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        byte data = switch (face) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            default -> 3;
        };
        if (this.isHeadOfBed()) {
            data = (byte)(data | 8);
        }

        this.setData(data);
    }

    @Override
    public BlockFace getFacing() {
        byte data = (byte)(this.getData() & 7);
        switch (data) {
            case 0:
                return BlockFace.SOUTH;
            case 1:
                return BlockFace.WEST;
            case 2:
                return BlockFace.NORTH;
            case 3:
            default:
                return BlockFace.EAST;
        }
    }

    @Override
    public String toString() {
        return (this.isHeadOfBed() ? "HEAD" : "FOOT") + " of " + super.toString() + " facing " + this.getFacing();
    }

    public Bed clone() {
        return (Bed)super.clone();
    }
}
