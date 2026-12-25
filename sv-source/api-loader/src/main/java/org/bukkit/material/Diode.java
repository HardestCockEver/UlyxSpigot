package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Diode extends MaterialData implements Directional, Redstone {
    protected static final BlockFace DEFAULT_DIRECTION = BlockFace.NORTH;
    protected static final int DEFAULT_DELAY = 1;
    protected static final boolean DEFAULT_STATE = false;

    public Diode() {
        this(DEFAULT_DIRECTION, 1, true);
    }

    public Diode(BlockFace facingDirection) {
        this(facingDirection, 1, false);
    }

    public Diode(BlockFace facingDirection, int delay) {
        this(facingDirection, delay, false);
    }

    public Diode(BlockFace facingDirection, int delay, boolean state) {
        super(state ? Material.LEGACY_DIODE_BLOCK_ON : Material.LEGACY_DIODE_BLOCK_OFF);
        this.setFacingDirection(facingDirection);
        this.setDelay(delay);
    }

    public Diode(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Diode(Material type, byte data) {
        super(type, data);
    }

    public void setDelay(int delay) {
        if (delay > 4) {
            delay = 4;
        }

        if (delay < 1) {
            delay = 1;
        }

        byte newData = (byte)(this.getData() & 3);
        this.setData((byte)(newData | delay - 1 << 2));
    }

    public int getDelay() {
        return (this.getData() >> 2) + 1;
    }

    @Override
    public void setFacingDirection(BlockFace face) {
        int delay = this.getDelay();

        this.setData(switch (face) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        });
        this.setDelay(delay);
    }

    @Override
    public BlockFace getFacing() {
        byte data = (byte)(this.getData() & 3);
        switch (data) {
            case 0:
            default:
                return BlockFace.NORTH;
            case 1:
                return BlockFace.EAST;
            case 2:
                return BlockFace.SOUTH;
            case 3:
                return BlockFace.WEST;
        }
    }

    @Override
    public String toString() {
        return super.toString() + " facing " + this.getFacing() + " with " + this.getDelay() + " ticks delay";
    }

    public Diode clone() {
        return (Diode)super.clone();
    }

    @Override
    public boolean isPowered() {
        return this.getItemType() == Material.LEGACY_DIODE_BLOCK_ON;
    }
}
