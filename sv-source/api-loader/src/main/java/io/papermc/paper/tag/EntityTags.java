package io.papermc.paper.tag;

import java.util.Objects;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.EntityType;

public class EntityTags {
    @Deprecated(since = "1.21.8")
    public static final EntitySetTag UNDEADS = replacedBy(Tag.ENTITY_TYPES_UNDEAD, "undeads");
    public static final EntitySetTag HORSES = new EntitySetTag(keyFor("horses")).contains("HORSE").ensureSize("HORSES", 3).lock();
    public static final EntitySetTag MINECARTS = new EntitySetTag(keyFor("minecarts")).contains("MINECART").ensureSize("MINECARTS", 7).lock();
    public static final EntitySetTag SPLITTING_MOBS = new EntitySetTag(keyFor("splitting_mobs")).add(EntityType.SLIME, EntityType.MAGMA_CUBE).lock();
    @Deprecated(since = "1.21")
    public static final EntitySetTag WATER_BASED = replacedBy(Tag.ENTITY_TYPES_AQUATIC, "water_based");

    private static NamespacedKey keyFor(String key) {
        return new NamespacedKey("paper", key + "_settag");
    }

    private static EntitySetTag replacedBy(Tag<EntityType> vanillaTag) {
        return replacedBy(vanillaTag, Objects.requireNonNull(vanillaTag).key().value());
    }

    private static EntitySetTag replacedBy(Tag<EntityType> vanillaTag, String legacyKey) {
        Objects.requireNonNull(vanillaTag);
        return new EntitySetTag(keyFor(legacyKey)).add(vanillaTag).lock();
    }
}
