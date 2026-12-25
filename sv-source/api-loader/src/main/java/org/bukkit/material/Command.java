package org.bukkit.material;

import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class Command extends MaterialData implements Redstone {
    public Command() {
        super(Material.LEGACY_COMMAND);
    }

    public Command(Material type) {
        super(type);
    }

    @Deprecated(since = "1.6.2")
    public Command(Material type, byte data) {
        super(type, data);
    }

    @Override
    public boolean isPowered() {
        return (this.getData() & 1) != 0;
    }

    public void setPowered(boolean bool) {
        this.setData((byte)(bool ? this.getData() | 1 : this.getData() & -2));
    }

    @Override
    public String toString() {
        return super.toString() + " " + (this.isPowered() ? "" : "NOT ") + "POWERED";
    }

    public Command clone() {
        return (Command)super.clone();
    }
}
