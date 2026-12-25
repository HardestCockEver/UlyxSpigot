package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class DirectionalContainer extends MaterialData implements Directional {
    public DirectionalContainer(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public DirectionalContainer(Material type, byte data) {
        super(type, data);
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        this.setData(switch (face) {
            case NORTH -> 2;
            case SOUTH -> 3;
            case WEST -> 4;
            default -> 5;
        });
    }

    @Override
    public BlockFace getFacing() {
        byte data = this.getData();
        switch (data) {
            case 2:
                return BlockFace.NORTH;
            case 3:
                return BlockFace.SOUTH;
            case 4:
                return BlockFace.WEST;
            case 5:
            default:
                return BlockFace.EAST;
        }
    }

    @Override
    public String toString() {
        return super.toString() + " facing " + this.getFacing();
    }

    public DirectionalContainer clone() {
        return (DirectionalContainer)super.clone();
    }
}
