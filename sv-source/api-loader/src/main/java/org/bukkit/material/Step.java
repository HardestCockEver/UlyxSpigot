package org.bukkit.material;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class Step extends TexturedMaterial {
    private static final List<Material> textures = new ArrayList<>();

    public Step() {
        super(Material.LEGACY_STEP);
    }

    public Step(Material type) {
        super(textures.contains(type) ? Material.LEGACY_STEP : type);
        if (textures.contains(type)) {
            this.setMaterial(type);
        }
    }

    @Deprecated(since = "1.6.2")
    public Step(Material type, byte data) {
        super(type, data);
    }

    @Override
    public List<Material> getTextures() {
        return textures;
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

    @Deprecated(since = "1.20.5")
    @Override
    protected int getTextureIndex() {
        return this.getData() & 7;
    }

    @Deprecated(since = "1.6.2")
    @Override
    protected void setTextureIndex(int idx) {
        this.setData((byte)(this.getData() & 8 | idx));
    }

    public Step clone() {
        return (Step)super.clone();
    }

    @Override
    public String toString() {
        return super.toString() + (this.isInverted() ? "inverted" : "");
    }

    static {
        textures.add(Material.LEGACY_STONE);
        textures.add(Material.LEGACY_SANDSTONE);
        textures.add(Material.LEGACY_WOOD);
        textures.add(Material.LEGACY_COBBLESTONE);
        textures.add(Material.LEGACY_BRICK);
        textures.add(Material.LEGACY_SMOOTH_BRICK);
        textures.add(Material.LEGACY_NETHER_BRICK);
        textures.add(Material.LEGACY_QUARTZ_BLOCK);
    }
}
