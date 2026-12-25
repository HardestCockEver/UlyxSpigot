package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Pumpkin extends MaterialData implements Directional {
    public Pumpkin() {
        super(Material.LEGACY_PUMPKIN);
    }

    public Pumpkin(BlockFace direction) {
        this();
        this.setFacingDirection(direction);
    }

    public Pumpkin(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Pumpkin(Material type, byte data) {
        super(type, data);
    }

    public boolean isLit() {
        return this.getItemType() == Material.LEGACY_JACK_O_LANTERN;
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        this.setData(switch (face) {
            case NORTH -> 0;
            case EAST -> 1;
            case SOUTH -> 2;
            default -> 3;
        });
    }

    @Override
    public BlockFace getFacing() {
        byte data = this.getData();
        switch (data) {
            case 0:
                return BlockFace.NORTH;
            case 1:
                return BlockFace.EAST;
            case 2:
                return BlockFace.SOUTH;
            case 3:
            default:
                return BlockFace.EAST;
        }
    }

    @Override
    public String toString() {
        return super.toString() + " facing " + this.getFacing() + " " + (this.isLit() ? "" : "NOT ") + "LIT";
    }

    public Pumpkin clone() {
        return (Pumpkin)super.clone();
    }
}
