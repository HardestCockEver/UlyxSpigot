package org.bukkit.permissions;

import java.util.Set;
import net.kyori.adventure.util.TriState;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface Permissible extends ServerOperator {
    boolean isPermissionSet(@NotNull String var1);

    boolean isPermissionSet(@NotNull Permission var1);

    boolean hasPermission(@NotNull String var1);

    boolean hasPermission(@NotNull Permission var1);

    @NotNull
    PermissionAttachment addAttachment(@NotNull Plugin var1, @NotNull String var2, boolean var3);

    @NotNull
    PermissionAttachment addAttachment(@NotNull Plugin var1);

    @Nullable
    PermissionAttachment addAttachment(@NotNull Plugin var1, @NotNull String var2, boolean var3, int var4);

    @Nullable
    PermissionAttachment addAttachment(@NotNull Plugin var1, int var2);

    void removeAttachment(@NotNull PermissionAttachment var1);

    void recalculatePermissions();

    @NotNull
    Set<PermissionAttachmentInfo> getEffectivePermissions();

    default @NotNull TriState permissionValue(@NotNull Permission permission) {
        return this.isPermissionSet(permission) ? TriState.byBoolean(this.hasPermission(permission)) : TriState.NOT_SET;
    }

    default @NotNull TriState permissionValue(@NotNull String permission) {
        return this.isPermissionSet(permission) ? TriState.byBoolean(this.hasPermission(permission)) : TriState.NOT_SET;
    }
}
