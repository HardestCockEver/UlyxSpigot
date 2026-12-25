package org.bukkit.material;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;

@Deprecated(since = "1.13", forRemoval = true)
public class MonsterEggs extends TexturedMaterial {
    private static final List<Material> textures = new ArrayList<>();

    public MonsterEggs() {
        super(Material.LEGACY_MONSTER_EGGS);
    }

    public MonsterEggs(Material type) {
        super(textures.contains(type) ? Material.LEGACY_MONSTER_EGGS : type);
        if (textures.contains(type)) {
            this.setMaterial(type);
        }
    }

    @Deprecated(since = "1.6.2")
    public MonsterEggs(Material type, byte data) {
        super(type, data);
    }

    @Override
    public List<Material> getTextures() {
        return textures;
    }

    public MonsterEggs clone() {
        return (MonsterEggs)super.clone();
    }

    static {
        textures.add(Material.LEGACY_STONE);
        textures.add(Material.LEGACY_COBBLESTONE);
        textures.add(Material.LEGACY_SMOOTH_BRICK);
    }
}
