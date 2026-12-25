package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import org.bukkit.GameEvent;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class GameEventTagKeys {
    public static final TagKey<GameEvent> ALLAY_CAN_LISTEN = create(Key.key("allay_can_listen"));
    public static final TagKey<GameEvent> IGNORE_VIBRATIONS_SNEAKING = create(Key.key("ignore_vibrations_sneaking"));
    public static final TagKey<GameEvent> SHRIEKER_CAN_LISTEN = create(Key.key("shrieker_can_listen"));
    public static final TagKey<GameEvent> VIBRATIONS = create(Key.key("vibrations"));
    public static final TagKey<GameEvent> WARDEN_CAN_LISTEN = create(Key.key("warden_can_listen"));

    private GameEventTagKeys() {
    }

    public static TagKey<GameEvent> create(Key key) {
        return TagKey.create(RegistryKey.GAME_EVENT, key);
    }
}
