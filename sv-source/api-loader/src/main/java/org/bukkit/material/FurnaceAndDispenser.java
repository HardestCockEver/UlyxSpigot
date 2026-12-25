package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class FurnaceAndDispenser extends DirectionalContainer {
    public FurnaceAndDispenser(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public FurnaceAndDispenser(Material type, byte data) {
        super(type, data);
    }

    public FurnaceAndDispenser clone() {
        return (FurnaceAndDispenser)super.clone();
    }
}
