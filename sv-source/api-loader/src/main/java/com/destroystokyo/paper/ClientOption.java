package com.destroystokyo.paper;

import java.util.Locale;
import net.kyori.adventure.translation.Translatable;
import net.kyori.adventure.util.Index;
import org.bukkit.inventory.MainHand;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ClientOption<T> {
    public static final ClientOption<SkinParts> SKIN_PARTS = new ClientOption<>(SkinParts.class);
    public static final ClientOption<Boolean> CHAT_COLORS_ENABLED = new ClientOption<>(Boolean.class);
    public static final ClientOption<ClientOption.ChatVisibility> CHAT_VISIBILITY = new ClientOption<>(ClientOption.ChatVisibility.class);
    public static final ClientOption<String> LOCALE = new ClientOption<>(String.class);
    public static final ClientOption<MainHand> MAIN_HAND = new ClientOption<>(MainHand.class);
    public static final ClientOption<Integer> VIEW_DISTANCE = new ClientOption<>(Integer.class);
    public static final ClientOption<Boolean> TEXT_FILTERING_ENABLED = new ClientOption<>(Boolean.class);
    public static final ClientOption<Boolean> ALLOW_SERVER_LISTINGS = new ClientOption<>(Boolean.class);
    public static final ClientOption<ClientOption.ParticleVisibility> PARTICLE_VISIBILITY = new ClientOption<>(ClientOption.ParticleVisibility.class);
    private final Class<T> type;

    private ClientOption(Class<T> type) {
        this.type = type;
    }

    public Class<T> getType() {
        return this.type;
    }

    public static enum ChatVisibility implements Translatable {
        FULL("options.chat.visibility.full"),
        SYSTEM("options.chat.visibility.system"),
        HIDDEN("options.chat.visibility.hidden"),
        @Deprecated(since = "1.15.2", forRemoval = true)
        UNKNOWN("unknown");

        public static final Index<String, ClientOption.ChatVisibility> NAMES = Index.create(
            ClientOption.ChatVisibility.class, chatVisibility -> chatVisibility.name().toLowerCase(Locale.ENGLISH)
        );
        private final String translationKey;

        private ChatVisibility(final String translationKey) {
            this.translationKey = translationKey;
        }

        public String translationKey() {
            if (this == UNKNOWN) {
                throw new UnsupportedOperationException(this.name() + " doesn't have a translation key");
            } else {
                return this.translationKey;
            }
        }
    }

    public static enum ParticleVisibility implements Translatable {
        ALL("options.particles.all"),
        DECREASED("options.particles.decreased"),
        MINIMAL("options.particles.minimal");

        public static final Index<String, ClientOption.ParticleVisibility> NAMES = Index.create(
            ClientOption.ParticleVisibility.class, particleVisibility -> particleVisibility.name().toLowerCase(Locale.ENGLISH)
        );
        private final String translationKey;

        private ParticleVisibility(final String translationKey) {
            this.translationKey = translationKey;
        }

        public String translationKey() {
            return this.translationKey;
        }
    }
}
