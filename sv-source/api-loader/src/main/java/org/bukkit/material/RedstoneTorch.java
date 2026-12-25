package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class RedstoneTorch extends Torch implements Redstone {
    public RedstoneTorch() {
        super(Material.LEGACY_REDSTONE_TORCH_ON);
    }

    public RedstoneTorch(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public RedstoneTorch(Material type, byte data) {
        super(type, data);
    }

    @Override
    public boolean isPowered() {
        return this.getItemType() == Material.LEGACY_REDSTONE_TORCH_ON;
    }

    @Override
    public String toString() {
        return super.toString() + " " + (this.isPowered() ? "" : "NOT ") + "POWERED";
    }

    public RedstoneTorch clone() {
        return (RedstoneTorch)super.clone();
    }
}
