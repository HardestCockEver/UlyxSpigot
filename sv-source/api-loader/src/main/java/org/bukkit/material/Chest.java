package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class Chest extends DirectionalContainer {
    public Chest() {
        super(Material.LEGACY_CHEST);
    }

    public Chest(BlockFace direction) {
        this();
        this.setFacingDirection(direction);
    }

    public Chest(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Chest(Material type, byte data) {
        super(type, data);
    }

    public Chest clone() {
        return (Chest)super.clone();
    }
}
