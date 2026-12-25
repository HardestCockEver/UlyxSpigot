package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Torch extends SimpleAttachableMaterialData {
    public Torch() {
        super(Material.LEGACY_TORCH);
    }

    public Torch(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Torch(Material type, byte data) {
        super(type, data);
    }

    @Override
    public BlockFace getAttachedFace() {
        byte data = this.getData();
        switch (data) {
            case 1:
                return BlockFace.WEST;
            case 2:
                return BlockFace.EAST;
            case 3:
                return BlockFace.NORTH;
            case 4:
                return BlockFace.SOUTH;
            case 5:
            default:
                return BlockFace.DOWN;
        }
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        this.setData(switch (face) {
            case EAST -> 1;
            case WEST -> 2;
            case SOUTH -> 3;
            case NORTH -> 4;
            default -> 5;
        });
    }

    public Torch clone() {
        return (Torch)super.clone();
    }
}
