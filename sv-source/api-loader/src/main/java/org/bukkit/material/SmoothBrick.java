package org.bukkit.material;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class SmoothBrick extends TexturedMaterial {
    private static final List<Material> textures = new ArrayList<>();

    public SmoothBrick() {
        super(Material.LEGACY_SMOOTH_BRICK);
    }

    public SmoothBrick(Material type) {
        super(textures.contains(type) ? Material.LEGACY_SMOOTH_BRICK : type);
        if (textures.contains(type)) {
            this.setMaterial(type);
        }
    }

    @Deprecated(since = "1.6.2")
    public SmoothBrick(Material type, byte data) {
        super(type, data);
    }

    @Override
    public List<Material> getTextures() {
        return textures;
    }

    public SmoothBrick clone() {
        return (SmoothBrick)super.clone();
    }

    static {
        textures.add(Material.LEGACY_STONE);
        textures.add(Material.LEGACY_MOSSY_COBBLESTONE);
        textures.add(Material.LEGACY_COBBLESTONE);
        textures.add(Material.LEGACY_SMOOTH_BRICK);
    }
}
