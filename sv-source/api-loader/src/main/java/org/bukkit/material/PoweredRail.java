package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class PoweredRail extends ExtendedRails implements Redstone {
    public PoweredRail() {
        super(Material.LEGACY_POWERED_RAIL);
    }

    public PoweredRail(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public PoweredRail(Material type, byte data) {
        super(type, data);
    }

    @Override
    public boolean isPowered() {
        return (this.getData() & 8) == 8;
    }

    public void setPowered(boolean isPowered) {
        this.setData((byte)(isPowered ? this.getData() | 8 : this.getData() & -9));
    }

    public PoweredRail clone() {
        return (PoweredRail)super.clone();
    }
}
