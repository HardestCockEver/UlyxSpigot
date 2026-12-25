package org.bukkit.block.spawner;

import com.google.common.base.Preconditions;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.configuration.serialization.ConfigurationSerializable;
import org.bukkit.configuration.serialization.SerializableAs;
import org.jetbrains.annotations.NotNull;

@SerializableAs("SpawnRule")
public class SpawnRule implements Cloneable, ConfigurationSerializable {
    private int minBlockLight;
    private int maxBlockLight;
    private int minSkyLight;
    private int maxSkyLight;

    public SpawnRule(int minBlockLight, int maxBlockLight, int minSkyLight, int maxSkyLight) {
        Preconditions.checkArgument(minBlockLight <= maxBlockLight, "minBlockLight must be <= maxBlockLight (%s <= %s)", minBlockLight, maxBlockLight);
        Preconditions.checkArgument(minSkyLight <= maxSkyLight, "minSkyLight must be <= maxSkyLight (%s <= %s)", minSkyLight, maxSkyLight);
        Preconditions.checkArgument(minBlockLight >= 0, "minBlockLight must be >= 0 (given %s)", minBlockLight);
        Preconditions.checkArgument(maxBlockLight >= 0, "maxBlockLight must be >= 0 (given %s)", maxBlockLight);
        Preconditions.checkArgument(minSkyLight >= 0, "minSkyLight must be >= 0 (given %s)", minSkyLight);
        Preconditions.checkArgument(maxSkyLight >= 0, "maxSkyLight must be >= 0 (given %s)", maxSkyLight);
        this.minBlockLight = minBlockLight;
        this.maxBlockLight = maxBlockLight;
        this.minSkyLight = minSkyLight;
        this.maxSkyLight = maxSkyLight;
    }

    public int getMinBlockLight() {
        return this.minBlockLight;
    }

    public void setMinBlockLight(int minBlockLight) {
        Preconditions.checkArgument(minBlockLight >= 0, "minBlockLight must be >= 0 (given %s)", minBlockLight);
        Preconditions.checkArgument(minBlockLight <= this.maxBlockLight, "minBlockLight must be <= maxBlockLight (%s <= %s)", minBlockLight, this.maxBlockLight);
        this.minBlockLight = minBlockLight;
    }

    public int getMaxBlockLight() {
        return this.maxBlockLight;
    }

    public void setMaxBlockLight(int maxBlockLight) {
        Preconditions.checkArgument(maxBlockLight >= 0, "maxBlockLight must be >= 0 (given %s)", maxBlockLight);
        this.maxBlockLight = maxBlockLight;
    }

    public int getMinSkyLight() {
        return this.minSkyLight;
    }

    public void setMinSkyLight(int minSkyLight) {
        Preconditions.checkArgument(minSkyLight >= 0, "minSkyLight must be >= 0 (given %s)", minSkyLight);
        Preconditions.checkArgument(minSkyLight <= this.maxSkyLight, "minSkyLight must be <= maxSkyLight (%s <= %s)", minSkyLight, this.maxSkyLight);
        this.minSkyLight = minSkyLight;
    }

    public int getMaxSkyLight() {
        return this.maxSkyLight;
    }

    public void setMaxSkyLight(int maxSkyLight) {
        Preconditions.checkArgument(maxSkyLight >= 0, "maxSkyLight must be >= 0 (given %s)", maxSkyLight);
        this.maxSkyLight = maxSkyLight;
    }

    @Override
    public boolean equals(Object obj) {
        return !(obj instanceof SpawnRule other)
            ? false
            : this.minBlockLight == other.minBlockLight
                && this.maxBlockLight == other.maxBlockLight
                && this.minSkyLight == other.minSkyLight
                && this.maxSkyLight == other.maxSkyLight;
    }

    @Override
    public int hashCode() {
        int hash = this.minBlockLight;
        hash = (hash << 4) + this.maxBlockLight;
        hash = (hash << 4) + this.minSkyLight;
        return (hash << 4) + this.maxSkyLight;
    }

    @NotNull
    public SpawnRule clone() {
        try {
            return (SpawnRule)super.clone();
        } catch (CloneNotSupportedException var2) {
            throw new Error(var2);
        }
    }

    @NotNull
    @Override
    public Map<String, Object> serialize() {
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> block = new LinkedHashMap<>();
        Map<String, Object> sky = new LinkedHashMap<>();
        block.put("min", this.getMinBlockLight());
        block.put("max", this.getMaxBlockLight());
        sky.put("min", this.getMinSkyLight());
        sky.put("max", this.getMaxSkyLight());
        result.put("block-light", block);
        result.put("sky-light", sky);
        return result;
    }

    @NotNull
    public static SpawnRule deserialize(@NotNull Map<String, Object> args) {
        int minBlock = 0;
        int maxBlock = 0;
        int minSky = 0;
        int maxSky = 0;
        Object block = args.get("block-light");
        Object sky = args.get("sky-light");
        if (block instanceof Map<?, ?> blockMap) {
            if (blockMap.containsKey("min")) {
                minBlock = (Integer)blockMap.get("min");
            }

            if (blockMap.containsKey("max")) {
                maxBlock = (Integer)blockMap.get("max");
            }
        }

        if (sky instanceof Map<?, ?> skyMap) {
            if (skyMap.containsKey("min")) {
                minSky = (Integer)skyMap.get("min");
            }

            if (skyMap.containsKey("max")) {
                maxSky = (Integer)skyMap.get("max");
            }
        }

        return new SpawnRule(minBlock, maxBlock, minSky, maxSky);
    }
}
