package io.papermc.paper.registry.keys;

import io.papermc.paper.annotation.GeneratedClass;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;
import org.bukkit.MusicInstrument;
import org.jspecify.annotations.NullMarked;

@NullMarked
@GeneratedClass
public final class InstrumentKeys {
    public static final TypedKey<MusicInstrument> ADMIRE_GOAT_HORN = create(Key.key("admire_goat_horn"));
    public static final TypedKey<MusicInstrument> CALL_GOAT_HORN = create(Key.key("call_goat_horn"));
    public static final TypedKey<MusicInstrument> DREAM_GOAT_HORN = create(Key.key("dream_goat_horn"));
    public static final TypedKey<MusicInstrument> FEEL_GOAT_HORN = create(Key.key("feel_goat_horn"));
    public static final TypedKey<MusicInstrument> PONDER_GOAT_HORN = create(Key.key("ponder_goat_horn"));
    public static final TypedKey<MusicInstrument> SEEK_GOAT_HORN = create(Key.key("seek_goat_horn"));
    public static final TypedKey<MusicInstrument> SING_GOAT_HORN = create(Key.key("sing_goat_horn"));
    public static final TypedKey<MusicInstrument> YEARN_GOAT_HORN = create(Key.key("yearn_goat_horn"));

    private InstrumentKeys() {
    }

    public static TypedKey<MusicInstrument> create(Key key) {
        return TypedKey.create(RegistryKey.INSTRUMENT, key);
    }
}
