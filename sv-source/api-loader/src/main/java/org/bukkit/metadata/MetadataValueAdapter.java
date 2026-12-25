package org.bukkit.metadata;

import com.google.common.base.Preconditions;
import java.lang.ref.WeakReference;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.NumberConversions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated
public abstract class MetadataValueAdapter implements MetadataValue {
    protected final WeakReference<Plugin> owningPlugin;

    protected MetadataValueAdapter(@NotNull Plugin owningPlugin) {
        Preconditions.checkArgument(owningPlugin != null, "owningPlugin cannot be null");
        this.owningPlugin = new WeakReference<>(owningPlugin);
    }

    @Nullable
    @Override
    public Plugin getOwningPlugin() {
        return this.owningPlugin.get();
    }

    @Override
    public int asInt() {
        return NumberConversions.toInt(this.value());
    }

    @Override
    public float asFloat() {
        return NumberConversions.toFloat(this.value());
    }

    @Override
    public double asDouble() {
        return NumberConversions.toDouble(this.value());
    }

    @Override
    public long asLong() {
        return NumberConversions.toLong(this.value());
    }

    @Override
    public short asShort() {
        return NumberConversions.toShort(this.value());
    }

    @Override
    public byte asByte() {
        return NumberConversions.toByte(this.value());
    }

    @Override
    public boolean asBoolean() {
        Object value = this.value();
        if (value instanceof Boolean) {
            return (Boolean)value;
        } else if (value instanceof Number) {
            return ((Number)value).intValue() != 0;
        } else {
            return value instanceof String ? Boolean.parseBoolean((String)value) : value != null;
        }
    }

    @NotNull
    @Override
    public String asString() {
        Object value = this.value();
        return value == null ? "" : value.toString();
    }
}
