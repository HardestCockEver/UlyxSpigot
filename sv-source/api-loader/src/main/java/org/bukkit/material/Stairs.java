package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Stairs extends MaterialData implements Directional {
    public Stairs(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Stairs(Material type, byte data) {
        super(type, data);
    }

    public BlockFace getAscendingDirection() {
        byte data = this.getData();
        switch (data & 3) {
            case 0:
            default:
                return BlockFace.EAST;
            case 1:
                return BlockFace.WEST;
            case 2:
                return BlockFace.SOUTH;
            case 3:
                return BlockFace.NORTH;
        }
    }

    public BlockFace getDescendingDirection() {
        return this.getAscendingDirection().getOppositeFace();
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        this.setData((byte)(this.getData() & 12 | switch (face) {
            case NORTH -> 3;
            case SOUTH -> 2;
            default -> 0;
            case WEST -> 1;
        }));
    }

    @Override
    public BlockFace getFacing() {
        return this.getDescendingDirection();
    }

    public boolean isInverted() {
        return (this.getData() & 4) != 0;
    }

    public void setInverted(boolean inv) {
        int dat = this.getData() & 3;
        if (inv) {
            dat |= 4;
        }

        this.setData((byte)dat);
    }

    @Override
    public String toString() {
        return super.toString() + " facing " + this.getFacing() + (this.isInverted() ? " inverted" : "");
    }

    public Stairs clone() {
        return (Stairs)super.clone();
    }
}
