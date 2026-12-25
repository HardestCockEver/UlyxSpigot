package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Skull extends MaterialData implements Directional {
    public Skull() {
        super(Material.LEGACY_SKULL);
    }

    public Skull(BlockFace direction) {
        this();
        this.setFacingDirection(direction);
    }

    public Skull(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Skull(Material type, byte data) {
        super(type, data);
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        this.setData((byte)(switch (face) {
            default -> 1;
            case NORTH -> 2;
            case WEST -> 4;
            case SOUTH -> 3;
            case EAST -> 5;
        }));
    }

    @Override
    public BlockFace getFacing() {
        int data = this.getData();
        switch (data) {
            case 1:
            default:
                return BlockFace.SELF;
            case 2:
                return BlockFace.NORTH;
            case 3:
                return BlockFace.SOUTH;
            case 4:
                return BlockFace.WEST;
            case 5:
                return BlockFace.EAST;
        }
    }

    @Override
    public String toString() {
        return super.toString() + " facing " + this.getFacing();
    }

    public Skull clone() {
        return (Skull)super.clone();
    }
}
