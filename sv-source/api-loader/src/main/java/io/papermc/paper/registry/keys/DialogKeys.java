package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class DialogKeys {
    public static final TypedKey<Dialog> CUSTOM_OPTIONS = create(Key.key("custom_options"));
    public static final TypedKey<Dialog> QUICK_ACTIONS = create(Key.key("quick_actions"));
    public static final TypedKey<Dialog> SERVER_LINKS = create(Key.key("server_links"));

    private DialogKeys() {
    }

    public static TypedKey<Dialog> create(Key key) {
        return TypedKey.create(RegistryKey.DIALOG, key);
    }
}
