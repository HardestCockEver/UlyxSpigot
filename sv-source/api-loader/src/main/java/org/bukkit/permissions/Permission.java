package org.bukkit.permissions;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class Permission {
    public static final PermissionDefault DEFAULT_PERMISSION = PermissionDefault.OP;
    private final String name;
    private final Map<String, Boolean> children = new LinkedHashMap<>();
    private PermissionDefault defaultValue = DEFAULT_PERMISSION;
    private String description;

    public Permission(@NotNull String name) {
        this(name, null, null, null);
    }

    public Permission(@NotNull String name, @Nullable String description) {
        this(name, description, null, null);
    }

    public Permission(@NotNull String name, @Nullable PermissionDefault defaultValue) {
        this(name, null, defaultValue, null);
    }

    public Permission(@NotNull String name, @Nullable String description, @Nullable PermissionDefault defaultValue) {
        this(name, description, defaultValue, null);
    }

    public Permission(@NotNull String name, @Nullable Map<String, Boolean> children) {
        this(name, null, null, children);
    }

    public Permission(@NotNull String name, @Nullable String description, @Nullable Map<String, Boolean> children) {
        this(name, description, null, children);
    }

    public Permission(@NotNull String name, @Nullable PermissionDefault defaultValue, @Nullable Map<String, Boolean> children) {
        this(name, null, defaultValue, children);
    }

    public Permission(@NotNull String name, @Nullable String description, @Nullable PermissionDefault defaultValue, @Nullable Map<String, Boolean> children) {
        Preconditions.checkArgument(name != null, "Name cannot be null");
        this.name = name;
        this.description = description == null ? "" : description;
        if (defaultValue != null) {
            this.defaultValue = defaultValue;
        }

        if (children != null) {
            this.children.putAll(children);
        }
    }

    @NotNull
    public String getName() {
        return this.name;
    }

    @NotNull
    public Map<String, Boolean> getChildren() {
        return this.children;
    }

    @NotNull
    public PermissionDefault getDefault() {
        return this.defaultValue;
    }

    public void setDefault(@NotNull PermissionDefault value) {
        if (this.defaultValue == null) {
            throw new IllegalArgumentException("Default value cannot be null");
        } else {
            this.defaultValue = value;
            this.recalculatePermissibles();
        }
    }

    @NotNull
    public String getDescription() {
        return this.description;
    }

    public void setDescription(@Nullable String value) {
        if (value == null) {
            this.description = "";
        } else {
            this.description = value;
        }
    }

    @NotNull
    public Set<Permissible> getPermissibles() {
        return Bukkit.getServer().getPluginManager().getPermissionSubscriptions(this.name);
    }

    public void recalculatePermissibles() {
        Set<Permissible> perms = this.getPermissibles();
        Bukkit.getServer().getPluginManager().recalculatePermissionDefaults(this);

        for (Permissible p : perms) {
            p.recalculatePermissions();
        }
    }

    @NotNull
    public Permission addParent(@NotNull String name, boolean value) {
        PluginManager pm = Bukkit.getServer().getPluginManager();
        String lname = name.toLowerCase(Locale.ROOT);
        Permission perm = pm.getPermission(lname);
        if (perm == null) {
            perm = new Permission(lname);
            pm.addPermission(perm);
        }

        this.addParent(perm, value);
        return perm;
    }

    public void addParent(@NotNull Permission perm, boolean value) {
        perm.getChildren().put(this.getName(), value);
        perm.recalculatePermissibles();
    }

    @NotNull
    public static List<Permission> loadPermissions(@NotNull Map<?, ?> data, @NotNull String error, @Nullable PermissionDefault def) {
        List<Permission> result = new ArrayList<>();

        for (Entry<?, ?> entry : data.entrySet()) {
            try {
                result.add(loadPermission(entry.getKey().toString(), (Map<?, ?>)entry.getValue(), def, result));
            } catch (Throwable var7) {
                Bukkit.getServer().getLogger().log(Level.SEVERE, String.format(error, entry.getKey()), var7);
            }
        }

        return result;
    }

    @NotNull
    public static Permission loadPermission(@NotNull String name, @NotNull Map<String, Object> data) {
        return loadPermission(name, data, DEFAULT_PERMISSION, null);
    }

    @NotNull
    public static Permission loadPermission(@NotNull String name, @NotNull Map<?, ?> data, @Nullable PermissionDefault def, @Nullable List<Permission> output) {
        Preconditions.checkArgument(name != null, "Name cannot be null");
        Preconditions.checkArgument(data != null, "Data cannot be null");
        String desc = null;
        Map<String, Boolean> children = null;
        if (data.get("default") != null) {
            PermissionDefault value = PermissionDefault.getByName(data.get("default").toString());
            if (value == null) {
                throw new IllegalArgumentException("'default' key contained unknown value");
            }

            def = value;
        }

        if (data.get("children") != null) {
            Object childrenNode = data.get("children");
            if (childrenNode instanceof Iterable) {
                children = new LinkedHashMap<>();

                for (Object child : (Iterable)childrenNode) {
                    if (child != null) {
                        children.put(child.toString(), Boolean.TRUE);
                    }
                }
            } else {
                if (!(childrenNode instanceof Map)) {
                    throw new IllegalArgumentException("'children' key is of wrong type");
                }

                children = extractChildren((Map<?, ?>)childrenNode, name, def, output);
            }
        }

        if (data.get("description") != null) {
            desc = data.get("description").toString();
        }

        return new Permission(name, desc, def, children);
    }

    @NotNull
    private static Map<String, Boolean> extractChildren(
        @NotNull Map<?, ?> input, @NotNull String name, @Nullable PermissionDefault def, @Nullable List<Permission> output
    ) {
        Map<String, Boolean> children = new LinkedHashMap<>();

        for (Entry<?, ?> entry : input.entrySet()) {
            if (entry.getValue() instanceof Boolean) {
                children.put(entry.getKey().toString(), (Boolean)entry.getValue());
            } else {
                if (!(entry.getValue() instanceof Map)) {
                    throw new IllegalArgumentException("Child '" + entry.getKey().toString() + "' contains invalid value");
                }

                try {
                    Permission perm = loadPermission(entry.getKey().toString(), (Map<?, ?>)entry.getValue(), def, output);
                    children.put(perm.getName(), Boolean.TRUE);
                    if (output != null) {
                        output.add(perm);
                    }
                } catch (Throwable var8) {
                    throw new IllegalArgumentException("Permission node '" + entry.getKey().toString() + "' in child of " + name + " is invalid", var8);
                }
            }
        }

        return children;
    }
}
