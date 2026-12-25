package org.bukkit.material;

import java.util.List;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public abstract class TexturedMaterial extends MaterialData {
    public TexturedMaterial(Material m) {
        super(m);
    }

    @Deprecated(since = "1.6.2")
    public TexturedMaterial(Material type, byte data) {
        super(type, data);
    }

    public abstract List<Material> getTextures();

    public Material getMaterial() {
        int n = this.getTextureIndex();
        if (n > this.getTextures().size() - 1) {
            n = 0;
        }

        return this.getTextures().get(n);
    }

    public void setMaterial(Material material) {
        if (this.getTextures().contains(material)) {
            this.setTextureIndex(this.getTextures().indexOf(material));
        } else {
            this.setTextureIndex(0);
        }
    }

    @Deprecated(since = "1.6.2")
    protected int getTextureIndex() {
        return this.getData();
    }

    @Deprecated(since = "1.6.2")
    protected void setTextureIndex(int idx) {
        this.setData((byte)idx);
    }

    @Override
    public String toString() {
        return this.getMaterial() + " " + super.toString();
    }

    public TexturedMaterial clone() {
        return (TexturedMaterial)super.clone();
    }
}
