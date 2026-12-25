package org.bukkit;

import com.destroystokyo.paper.Namespaced;
import com.google.common.base.Preconditions;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.UUID;
import net.kyori.adventure.key.Key;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Internal;

public final class NamespacedKey implements Key, Namespaced {
    public static final String MINECRAFT = "minecraft";
    public static final String BUKKIT = "bukkit";
    private final String namespace;
    private final String key;

    public NamespacedKey(@NotNull String namespace, @NotNull String key) {
        Preconditions.checkArgument(namespace != null, "Namespace cannot be null");
        Preconditions.checkArgument(key != null, "Key cannot be null");
        this.namespace = namespace;
        this.key = key;
        this.validate();
    }

    public NamespacedKey(@NotNull Plugin plugin, @NotNull String key) {
        Preconditions.checkArgument(plugin != null, "Plugin cannot be null");
        Preconditions.checkArgument(key != null, "Key cannot be null");
        this.namespace = plugin.namespace();
        this.key = key.toLowerCase(Locale.ROOT);
        this.validate();
    }

    private void validate() {
        Preconditions.checkArgument(this.namespace.length() + 1 + this.key.length() <= 32767, "NamespacedKey must be less than 32768 characters");
        checkError("[a-z0-9_-.]", "namespace", this.namespace, Key.checkNamespace(this.namespace));
        checkError("[a-z0-9_-./]", "key", this.key, Key.checkValue(this.key));
    }

    private static void checkError(String pattern, String name, String value, OptionalInt index) {
        index.ifPresent(
            indexValue -> {
                char character = value.charAt(indexValue);
                throw new IllegalArgumentException(
                    String.format(
                        "Non %s character in %s '%s' at index %d ('%s', bytes: %s)",
                        pattern,
                        name,
                        value,
                        indexValue,
                        character,
                        Arrays.toString(String.valueOf(character).getBytes(StandardCharsets.UTF_8))
                    )
                );
            }
        );
    }

    @NotNull
    @Override
    public String getNamespace() {
        return this.namespace;
    }

    @NotNull
    @Override
    public String getKey() {
        return this.key;
    }

    @Override
    public int hashCode() {
        int result = this.namespace.hashCode();
        return 31 * result + this.key.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        } else {
            return !(obj instanceof Key key) ? false : this.namespace.equals(key.namespace()) && this.key.equals(key.value());
        }
    }

    @Override
    public String toString() {
        return this.namespace + ":" + this.key;
    }

    @Deprecated(since = "1.20.5")
    @Internal
    @NotNull
    public static NamespacedKey randomKey() {
        return new NamespacedKey("bukkit", UUID.randomUUID().toString());
    }

    @NotNull
    public static NamespacedKey minecraft(@NotNull String key) {
        return new NamespacedKey("minecraft", key);
    }

    @Nullable
    public static NamespacedKey fromString(@NotNull String string, @Nullable Plugin defaultNamespace) {
        Preconditions.checkArgument(string != null, "Input string must not be null");
        if (!string.isEmpty() && string.length() <= 32767) {
            String[] components = string.split(":", 3);
            if (components.length > 2) {
                return null;
            } else {
                String key = components.length == 2 ? components[1] : "";
                if (components.length == 1) {
                    String value = components[0];
                    if (!value.isEmpty() && Key.parseableValue(value)) {
                        return defaultNamespace != null ? new NamespacedKey(defaultNamespace, value) : minecraft(value);
                    } else {
                        return null;
                    }
                } else if (components.length == 2 && !Key.parseableValue(key)) {
                    return null;
                } else {
                    String namespace = components[0];
                    if (namespace.isEmpty()) {
                        return defaultNamespace != null ? new NamespacedKey(defaultNamespace, key) : minecraft(key);
                    } else {
                        return !Key.parseableNamespace(namespace) ? null : new NamespacedKey(namespace, key);
                    }
                }
            }
        } else {
            return null;
        }
    }

    @Nullable
    public static NamespacedKey fromString(@NotNull String key) {
        return fromString(key, null);
    }

    @NotNull
    public String namespace() {
        return this.getNamespace();
    }

    @NotNull
    public String value() {
        return this.getKey();
    }

    @NotNull
    public String asString() {
        return this.toString();
    }
}
