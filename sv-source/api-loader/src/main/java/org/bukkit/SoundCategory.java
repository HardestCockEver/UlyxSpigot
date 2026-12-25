package org.bukkit;

import net.kyori.adventure.sound.Sound.Source;
import net.kyori.adventure.sound.Sound.Source.Provider;
import org.jspecify.annotations.NullMarked;

@NullMarked
public enum SoundCategory implements Provider {
    MASTER,
    MUSIC,
    RECORDS,
    WEATHER,
    BLOCKS,
    HOSTILE,
    NEUTRAL,
    PLAYERS,
    AMBIENT,
    VOICE,
    UI;

    public Source soundSource() {
        return switch (this) {
            case MASTER -> Source.MASTER;
            case MUSIC -> Source.MUSIC;
            case RECORDS -> Source.RECORD;
            case WEATHER -> Source.WEATHER;
            case BLOCKS -> Source.BLOCK;
            case HOSTILE -> Source.HOSTILE;
            case NEUTRAL -> Source.NEUTRAL;
            case PLAYERS -> Source.PLAYER;
            case AMBIENT -> Source.AMBIENT;
            case VOICE -> Source.VOICE;
            case UI -> Source.UI;
        };
    }
}
