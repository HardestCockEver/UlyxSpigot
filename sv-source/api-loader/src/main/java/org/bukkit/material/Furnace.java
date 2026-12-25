package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Furnace extends FurnaceAndDispenser {
    public Furnace() {
        super(Material.LEGACY_FURNACE);
    }

    public Furnace(BlockFace direction) {
        this();
        this.setFacingDirection(direction);
    }

    public Furnace(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Furnace(Material type, byte data) {
        super(type, data);
    }

    public Furnace clone() {
        return (Furnace)super.clone();
    }
}
