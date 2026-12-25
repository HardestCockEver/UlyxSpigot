package io.papermc.paper.plugin.configuration;

import java.util.List;
import java.util.Locale;
import net.kyori.adventure.key.Namespaced;
import net.kyori.adventure.key.KeyPattern.Namespace;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginLoadOrder;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@NonExtendable
public interface PluginMeta extends Namespaced {
    String getName();

    default String getDisplayName() {
        return this.getName() + " v" + this.getVersion();
    }

    String getMainClass();

    PluginLoadOrder getLoadOrder();

    String getVersion();

    @Nullable String getLoggerPrefix();

    List<String> getPluginDependencies();

    List<String> getPluginSoftDependencies();

    List<String> getLoadBeforePlugins();

    List<String> getProvidedPlugins();

    List<String> getAuthors();

    List<String> getContributors();

    @Nullable String getDescription();

    @Nullable String getWebsite();

    List<Permission> getPermissions();

    PermissionDefault getPermissionDefault();

    @Nullable String getAPIVersion();

    @Namespace
    default String namespace() {
        return this.getName().toLowerCase(Locale.ROOT);
    }
}
