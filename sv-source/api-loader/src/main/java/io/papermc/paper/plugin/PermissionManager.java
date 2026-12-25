package io.papermc.paper.plugin;

import java.util.List;
import java.util.Set;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.Permission;
import org.jetbrains.annotations.ApiStatus.Experimental;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Experimental
public interface PermissionManager {
    @Nullable Permission getPermission(String var1);

    void addPermission(Permission var1);

    void removePermission(Permission var1);

    void removePermission(String var1);

    Set<Permission> getDefaultPermissions(boolean var1);

    void recalculatePermissionDefaults(Permission var1);

    void subscribeToPermission(String var1, Permissible var2);

    void unsubscribeFromPermission(String var1, Permissible var2);

    Set<Permissible> getPermissionSubscriptions(String var1);

    void subscribeToDefaultPerms(boolean var1, Permissible var2);

    void unsubscribeFromDefaultPerms(boolean var1, Permissible var2);

    Set<Permissible> getDefaultPermSubscriptions(boolean var1);

    Set<Permission> getPermissions();

    void addPermissions(List<Permission> var1);

    void clearPermissions();
}
