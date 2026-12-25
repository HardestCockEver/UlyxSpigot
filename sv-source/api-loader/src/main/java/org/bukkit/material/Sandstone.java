package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.SandstoneType;

@Deprecated(since = "1.13", forRemoval = true)
public class Sandstone extends MaterialData {
    public Sandstone() {
        super(Material.LEGACY_SANDSTONE);
    }

    public Sandstone(SandstoneType type) {
        this();
        this.setType(type);
    }

    public Sandstone(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Sandstone(Material type, byte data) {
        super(type, data);
    }

    public SandstoneType getType() {
        return SandstoneType.getByData(this.getData());
    }

    public void setType(SandstoneType type) {
        this.setData(type.getData());
    }

    @Override
    public String toString() {
        return this.getType() + " " + super.toString();
    }

    public Sandstone clone() {
        return (Sandstone)super.clone();
    }
}
