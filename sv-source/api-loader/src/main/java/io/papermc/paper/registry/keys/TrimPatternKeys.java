package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class TrimPatternKeys {
    public static final TypedKey<TrimPattern> BOLT = create(Key.key("bolt"));
    public static final TypedKey<TrimPattern> COAST = create(Key.key("coast"));
    public static final TypedKey<TrimPattern> DUNE = create(Key.key("dune"));
    public static final TypedKey<TrimPattern> EYE = create(Key.key("eye"));
    public static final TypedKey<TrimPattern> FLOW = create(Key.key("flow"));
    public static final TypedKey<TrimPattern> HOST = create(Key.key("host"));
    public static final TypedKey<TrimPattern> RAISER = create(Key.key("raiser"));
    public static final TypedKey<TrimPattern> RIB = create(Key.key("rib"));
    public static final TypedKey<TrimPattern> SENTRY = create(Key.key("sentry"));
    public static final TypedKey<TrimPattern> SHAPER = create(Key.key("shaper"));
    public static final TypedKey<TrimPattern> SILENCE = create(Key.key("silence"));
    public static final TypedKey<TrimPattern> SNOUT = create(Key.key("snout"));
    public static final TypedKey<TrimPattern> SPIRE = create(Key.key("spire"));
    public static final TypedKey<TrimPattern> TIDE = create(Key.key("tide"));
    public static final TypedKey<TrimPattern> VEX = create(Key.key("vex"));
    public static final TypedKey<TrimPattern> WARD = create(Key.key("ward"));
    public static final TypedKey<TrimPattern> WAYFINDER = create(Key.key("wayfinder"));
    public static final TypedKey<TrimPattern> WILD = create(Key.key("wild"));

    private TrimPatternKeys() {
    }

    public static TypedKey<TrimPattern> create(Key key) {
        return TypedKey.create(RegistryKey.TRIM_PATTERN, key);
    }
}
