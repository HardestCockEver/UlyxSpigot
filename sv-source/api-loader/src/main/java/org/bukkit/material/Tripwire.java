package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class Tripwire extends MaterialData {
    public Tripwire() {
        super(Material.LEGACY_TRIPWIRE);
    }

    @Deprecated(since = "1.6.2")
    public Tripwire(Material type, byte data) {
        super(type, data);
    }

    public boolean isActivated() {
        return (this.getData() & 4) != 0;
    }

    public void setActivated(boolean act) {
        int dat = this.getData() & 11;
        if (act) {
            dat |= 4;
        }

        this.setData((byte)dat);
    }

    public boolean isObjectTriggering() {
        return (this.getData() & 1) != 0;
    }

    public void setObjectTriggering(boolean trig) {
        int dat = this.getData() & 14;
        if (trig) {
            dat |= 1;
        }

        this.setData((byte)dat);
    }

    public Tripwire clone() {
        return (Tripwire)super.clone();
    }

    @Override
    public String toString() {
        return super.toString() + (this.isActivated() ? " Activated" : "") + (this.isObjectTriggering() ? " Triggered" : "");
    }
}
