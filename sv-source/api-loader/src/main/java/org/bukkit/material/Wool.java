package org.bukkit.material;

import org.bukkit.DyeColor;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class Wool extends MaterialData implements Colorable {
    public Wool() {
        super(Material.LEGACY_WOOL);
    }

    public Wool(DyeColor color) {
        this();
        this.setColor(color);
    }

    public Wool(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Wool(Material type, byte data) {
        super(type, data);
    }

    @Override
    public DyeColor getColor() {
        return DyeColor.getByWoolData(this.getData());
    }

    @Override
    public void setColor(DyeColor color) {
        this.setData(color.getWoolData());
    }

    @Override
    public String toString() {
        return this.getColor() + " " + super.toString();
    }

    public Wool clone() {
        return (Wool)super.clone();
    }
}
