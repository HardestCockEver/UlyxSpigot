package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class PressurePlate extends MaterialData implements PressureSensor {
    public PressurePlate() {
        super(Material.LEGACY_WOOD_PLATE);
    }

    public PressurePlate(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public PressurePlate(Material type, byte data) {
        super(type, data);
    }

    @Override
    public boolean isPressed() {
        return this.getData() == 1;
    }

    @Override
    public String toString() {
        return super.toString() + (this.isPressed() ? " PRESSED" : "");
    }

    public PressurePlate clone() {
        return (PressurePlate)super.clone();
    }
}
