package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.TreeSpecies;

@Deprecated(since = "1.13", forRemoval = true)
public class WoodenStep extends Wood {
    protected static final Material DEFAULT_TYPE = Material.LEGACY_WOOD_STEP;
    protected static final boolean DEFAULT_INVERTED = false;

    public WoodenStep() {
        this(DEFAULT_SPECIES, false);
    }

    public WoodenStep(TreeSpecies species) {
        this(species, false);
    }

    public WoodenStep(TreeSpecies species, boolean inv) {
        super(DEFAULT_TYPE, species);
        this.setInverted(inv);
    }

    @Deprecated(since = "1.6.2")
    public WoodenStep(Material type, byte data) {
        super(type, data);
    }

    public boolean isInverted() {
        return (this.getData() & 8) != 0;
    }

    public void setInverted(boolean inv) {
        int dat = this.getData() & 7;
        if (inv) {
            dat |= 8;
        }

        this.setData((byte)dat);
    }

    public WoodenStep clone() {
        return (WoodenStep)super.clone();
    }

    @Override
    public String toString() {
        return super.toString() + " " + this.getSpecies() + (this.isInverted() ? " inverted" : "");
    }
}
