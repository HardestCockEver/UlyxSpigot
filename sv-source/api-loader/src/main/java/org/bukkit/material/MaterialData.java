package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

@Deprecated(since = "1.13", forRemoval = true)
public class MaterialData implements Cloneable {
    private final Material type;
    private byte data = 0;

    public MaterialData(Material type) {
        this(type, (byte)0);
    }

    @Deprecated(since = "1.6.2")
    public MaterialData(Material type, byte data) {
        this.type = type;
        this.data = data;
    }

    @Deprecated(since = "1.6.2")
    public byte getData() {
        return this.data;
    }

    @Deprecated(since = "1.6.2")
    public void setData(byte data) {
        this.data = data;
    }

    public Material getItemType() {
        return this.type;
    }

    @Deprecated(since = "1.12")
    public ItemStack toItemStack() {
        return new ItemStack(this.type, 0, this.data);
    }

    public ItemStack toItemStack(int amount) {
        return new ItemStack(this.type, amount, this.data);
    }

    @Override
    public String toString() {
        return this.getItemType() + "(" + this.getData() + ")";
    }

    @Override
    public int hashCode() {
        return this.getItemType().hashCode() << 8 ^ this.getData();
    }

    @Override
    public boolean equals(Object obj) {
        return obj != null && obj instanceof MaterialData md ? md.getItemType() == this.getItemType() && md.getData() == this.getData() : false;
    }

    public MaterialData clone() {
        try {
            return (MaterialData)super.clone();
        } catch (CloneNotSupportedException var2) {
            throw new Error(var2);
        }
    }
}
