package org.bukkit.material;

import org.bukkit.GrassSpecies;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class LongGrass extends MaterialData {
    public LongGrass() {
        super(Material.LEGACY_LONG_GRASS);
    }

    public LongGrass(GrassSpecies species) {
        this();
        this.setSpecies(species);
    }

    public LongGrass(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public LongGrass(Material type, byte data) {
        super(type, data);
    }

    public GrassSpecies getSpecies() {
        return GrassSpecies.getByData(this.getData());
    }

    public void setSpecies(GrassSpecies species) {
        this.setData(species.getData());
    }

    @Override
    public String toString() {
        return this.getSpecies() + " " + super.toString();
    }

    public LongGrass clone() {
        return (LongGrass)super.clone();
    }
}
