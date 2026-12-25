package org.bukkit;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.KeyPattern.Value;
import net.kyori.adventure.text.Component;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface JukeboxSong extends Keyed, Translatable {
    JukeboxSong ELEVEN = get("11");
    JukeboxSong THIRTEEN = get("13");
    JukeboxSong FIVE = get("5");
    JukeboxSong BLOCKS = get("blocks");
    JukeboxSong CAT = get("cat");
    JukeboxSong CHIRP = get("chirp");
    JukeboxSong CREATOR = get("creator");
    JukeboxSong CREATOR_MUSIC_BOX = get("creator_music_box");
    JukeboxSong FAR = get("far");
    JukeboxSong LAVA_CHICKEN = get("lava_chicken");
    JukeboxSong MALL = get("mall");
    JukeboxSong MELLOHI = get("mellohi");
    JukeboxSong OTHERSIDE = get("otherside");
    JukeboxSong PIGSTEP = get("pigstep");
    JukeboxSong PRECIPICE = get("precipice");
    JukeboxSong RELIC = get("relic");
    JukeboxSong STAL = get("stal");
    JukeboxSong STRAD = get("strad");
    JukeboxSong TEARS = get("tears");
    JukeboxSong WAIT = get("wait");
    JukeboxSong WARD = get("ward");

    private static JukeboxSong get(@Value String key) {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.JUKEBOX_SONG).getOrThrow(Key.key("minecraft", key));
    }

    @Deprecated(forRemoval = true)
    @Override
    String getTranslationKey();

    Sound getSound();

    Component getDescription();

    float getLengthInSeconds();

    int getComparatorOutput();
}
