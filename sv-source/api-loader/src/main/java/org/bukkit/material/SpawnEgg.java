package org.bukkit.material;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

@Deprecated(since = "1.13", forRemoval = true)
public class SpawnEgg extends MaterialData {
    public SpawnEgg() {
        super(Material.LEGACY_MONSTER_EGG);
    }

    @Deprecated(since = "1.6.2")
    public SpawnEgg(Material type, byte data) {
        super(type, data);
    }

    @Deprecated(since = "1.6.2")
    public SpawnEgg(byte data) {
        super(Material.LEGACY_MONSTER_EGG, data);
    }

    public SpawnEgg(EntityType type) {
        this();
        this.setSpawnedType(type);
    }

    @Deprecated(since = "1.9")
    public EntityType getSpawnedType() {
        return EntityType.fromId(this.getData());
    }

    @Deprecated(since = "1.9")
    public void setSpawnedType(EntityType type) {
        this.setData((byte)type.getTypeId());
    }

    @Override
    public String toString() {
        return "SPAWN EGG{" + this.getSpawnedType() + "}";
    }

    public SpawnEgg clone() {
        return (SpawnEgg)super.clone();
    }
}
