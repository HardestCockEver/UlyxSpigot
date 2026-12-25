package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class CocoaPlant extends MaterialData implements Directional, Attachable {
    public CocoaPlant() {
        super(Material.LEGACY_COCOA);
    }

    @Deprecated(since = "1.6.2")
    public CocoaPlant(Material type, byte data) {
        super(type, data);
    }

    public CocoaPlant(CocoaPlant.CocoaPlantSize sz) {
        this();
        this.setSize(sz);
    }

    public CocoaPlant(CocoaPlant.CocoaPlantSize sz, BlockFace dir) {
        this();
        this.setSize(sz);
        this.setFacingDirection(dir);
    }

    public CocoaPlant.CocoaPlantSize getSize() {
        switch (this.getData() & 12) {
            case 0:
                return CocoaPlant.CocoaPlantSize.SMALL;
            case 4:
                return CocoaPlant.CocoaPlantSize.MEDIUM;
            default:
                return CocoaPlant.CocoaPlantSize.LARGE;
        }
    }

    public void setSize(CocoaPlant.CocoaPlantSize sz) {
        int dat = this.getData() & 3;

        this.setData((byte)(switch (sz) {
            case MEDIUM -> 4;
            case LARGE -> 8;
        }));
    }

    @Override
    public BlockFace getAttachedFace() {
        return this.getFacing().getOppositeFace();
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        int dat = this.getData() & 12;

        this.setData((byte)(switch (face) {
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
        }));
    }

    @Override
    public BlockFace getFacing() {
        switch (this.getData() & 3) {
            case 0:
                return BlockFace.SOUTH;
            case 1:
                return BlockFace.WEST;
            case 2:
                return BlockFace.NORTH;
            case 3:
                return BlockFace.EAST;
            default:
                return null;
        }
    }

    public CocoaPlant clone() {
        return (CocoaPlant)super.clone();
    }

    @Override
    public String toString() {
        return super.toString() + " facing " + this.getFacing() + " " + this.getSize();
    }

    public static enum CocoaPlantSize {
        SMALL,
        MEDIUM,
        LARGE;
    }
}
