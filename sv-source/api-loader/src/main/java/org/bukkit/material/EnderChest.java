package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.block.BlockFace;

@Deprecated(since = "1.13", forRemoval = true)
public class EnderChest extends DirectionalContainer {
    public EnderChest() {
        super(Material.LEGACY_ENDER_CHEST);
    }

    public EnderChest(BlockFace direction) {
        this();
        this.setFacingDirection(direction);
    }

    public EnderChest(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public EnderChest(Material type, byte data) {
        super(type, data);
    }

    public EnderChest clone() {
        return (EnderChest)super.clone();
    }
}
