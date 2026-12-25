package org.bukkit.inventory.meta.trim;

import com.google.common.base.Preconditions;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

public class ArmorTrim {
    private final TrimMaterial material;
    private final TrimPattern pattern;

    public ArmorTrim(@NotNull TrimMaterial material, @NotNull TrimPattern pattern) {
        Preconditions.checkArgument(material != null, "material must not be null");
        Preconditions.checkArgument(pattern != null, "pattern must not be null");
        this.material = material;
        this.pattern = pattern;
    }

    @NotNull
    public TrimMaterial getMaterial() {
        return this.material;
    }

    @NotNull
    public TrimPattern getPattern() {
        return this.pattern;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 31 * hash + Objects.hashCode(this.material);
        return 31 * hash + Objects.hashCode(this.pattern);
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) {
            return true;
        } else {
            return !(obj instanceof ArmorTrim other) ? false : this.material == other.material && this.pattern == other.pattern;
        }
    }
}
