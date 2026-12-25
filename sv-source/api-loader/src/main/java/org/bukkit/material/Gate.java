package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Gate extends MaterialData implements Directional, Openable {
    private static final byte OPEN_BIT = 4;
    private static final byte DIR_BIT = 3;
    private static final byte GATE_SOUTH = 0;
    private static final byte GATE_WEST = 1;
    private static final byte GATE_NORTH = 2;
    private static final byte GATE_EAST = 3;

    public Gate() {
        super(Material.LEGACY_FENCE_GATE);
    }

    @Deprecated(since = "1.13")
    public Gate(Material type, byte data) {
        super(type, data);
    }

    public Gate(byte data) {
        super(Material.LEGACY_FENCE_GATE, data);
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        byte data = (byte)(this.getData() & -4);

        this.setData(switch (face) {
            default -> (byte)(data | 0);
            case SOUTH -> (byte)(data | 1);
            case WEST -> (byte)(data | 2);
            case NORTH -> (byte)(data | 3);
        });
    }

    @Override
    public BlockFace getFacing() {
        switch (this.getData() & 3) {
            case 0:
                return BlockFace.EAST;
            case 1:
                return BlockFace.SOUTH;
            case 2:
                return BlockFace.WEST;
            case 3:
                return BlockFace.NORTH;
            default:
                return BlockFace.EAST;
        }
    }

    @Override
    public boolean isOpen() {
        return (this.getData() & 4) > 0;
    }

    @Override
    public void setOpen(boolean isOpen) {
        byte data = this.getData();
        if (isOpen) {
            data = (byte)(data | 4);
        } else {
            data = (byte)(data & -5);
        }

        this.setData(data);
    }

    @Override
    public String toString() {
        return (this.isOpen() ? "OPEN " : "CLOSED ") + " facing and opening " + this.getFacing();
    }

    public Gate clone() {
        return (Gate)super.clone();
    }
}
