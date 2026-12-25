package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class DetectorRail extends ExtendedRails implements PressureSensor {
    public DetectorRail() {
        super(Material.LEGACY_DETECTOR_RAIL);
    }

    public DetectorRail(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public DetectorRail(Material type, byte data) {
        super(type, data);
    }

    @Override
    public boolean isPressed() {
        return (this.getData() & 8) == 8;
    }

    public void setPressed(boolean isPressed) {
        this.setData((byte)(isPressed ? this.getData() | 8 : this.getData() & -9));
    }

    public DetectorRail clone() {
        return (DetectorRail)super.clone();
    }
}
