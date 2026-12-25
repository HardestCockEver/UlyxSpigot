package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Ladder extends SimpleAttachableMaterialData {
    public Ladder() {
        super(Material.LEGACY_LADDER);
    }

    public Ladder(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Ladder(Material type, byte data) {
        super(type, data);
    }

    @Override
    public BlockFace getAttachedFace() {
        byte data = this.getData();
        switch (data) {
            case 2:
                return BlockFace.SOUTH;
            case 3:
                return BlockFace.NORTH;
            case 4:
                return BlockFace.EAST;
            case 5:
                return BlockFace.WEST;
            default:
                return null;
        }
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        byte data = 0;
        switch (face) {
            case SOUTH:
                data = 2;
                break;
            case NORTH:
                data = 3;
                break;
            case EAST:
                data = 4;
                break;
            case WEST:
                data = 5;
        }

        this.setData(data);
    }

    public Ladder clone() {
        return (Ladder)super.clone();
    }
}
