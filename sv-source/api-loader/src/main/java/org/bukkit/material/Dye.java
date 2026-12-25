package org.bukkit.material;

import org.bukkit.DyeColor;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class Dye extends MaterialData implements Colorable {
    public Dye() {
        super(Material.LEGACY_INK_SACK);
    }

    public Dye(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Dye(Material type, byte data) {
        super(type, data);
    }

    public Dye(DyeColor color) {
        super(Material.LEGACY_INK_SACK, color.getDyeData());
    }

    @Override
    public DyeColor getColor() {
        return DyeColor.getByDyeData(this.getData());
    }

    @Override
    public void setColor(DyeColor color) {
        this.setData(color.getDyeData());
    }

    @Override
    public String toString() {
        return this.getColor() + " DYE(" + this.getData() + ")";
    }

    public Dye clone() {
        return (Dye)super.clone();
    }
}
