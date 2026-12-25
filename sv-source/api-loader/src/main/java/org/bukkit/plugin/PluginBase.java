package org.bukkit.plugin;

import org.jetbrains.annotations.NotNull;

public abstract class PluginBase implements Plugin {
    @Override
    public final int hashCode() {
        return this.getName().hashCode();
    }

    @Override
    public final boolean equals(Object obj) {
        if (this == obj) {
            return true;
        } else if (obj == null) {
            return false;
        } else {
            return !(obj instanceof Plugin) ? false : this.getName().equals(((Plugin)obj).getName());
        }
    }

    @NotNull
    @Override
    public final String getName() {
        return this.getPluginMeta().getName();
    }

    @NotNull
    public String namespace() {
        return this.getPluginMeta().namespace();
    }
}
