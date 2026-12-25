package io.papermc.paper.registry.keys.tags;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class DialogTagKeys {
    public static final TagKey<Dialog> PAUSE_SCREEN_ADDITIONS = create(Key.key("pause_screen_additions"));
    public static final TagKey<Dialog> QUICK_ACTIONS = create(Key.key("quick_actions"));

    private DialogTagKeys() {
    }

    public static TagKey<Dialog> create(Key key) {
        return TagKey.create(RegistryKey.DIALOG, key);
    }
}
