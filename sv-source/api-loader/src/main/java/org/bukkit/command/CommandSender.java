package org.bukkit.command;

import java.util.UUID;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.MessageType;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Server;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Obsolete;

public interface CommandSender extends Audience, Permissible {
    @Obsolete
    void sendMessage(@NotNull String var1);

    @Obsolete
    void sendMessage(@NotNull String... var1);

    @Deprecated
    void sendMessage(@Nullable UUID var1, @NotNull String var2);

    @Deprecated
    void sendMessage(@Nullable UUID var1, @NotNull String... var2);

    @NotNull
    Server getServer();

    @NotNull
    String getName();

    @NotNull
    CommandSender.Spigot spigot();

    @NotNull Component name();

    default void sendMessage(@NotNull Identity identity, @NotNull Component message, @NotNull MessageType type) {
        this.sendMessage(LegacyComponentSerializer.legacySection().serialize(message));
    }

    default void sendRichMessage(@NotNull String message) {
        this.sendMessage(MiniMessage.miniMessage().deserialize(message, this));
    }

    default void sendRichMessage(@NotNull String message, @NotNull TagResolver... resolvers) {
        this.sendMessage(MiniMessage.miniMessage().deserialize(message, this, resolvers));
    }

    default void sendPlainMessage(@NotNull String message) {
        this.sendMessage(Component.text(message));
    }

    @Deprecated
    default void sendMessage(@NotNull BaseComponent component) {
        this.sendMessage(component.toLegacyText());
    }

    @Deprecated
    default void sendMessage(@NotNull BaseComponent... components) {
        this.sendMessage(new TextComponent(components).toLegacyText());
    }

    public static class Spigot {
        @Deprecated
        public void sendMessage(@NotNull BaseComponent component) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(@NotNull BaseComponent... components) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(@Nullable UUID sender, @NotNull BaseComponent component) {
            throw new UnsupportedOperationException("Not supported yet.");
        }

        @Deprecated
        public void sendMessage(@Nullable UUID sender, @NotNull BaseComponent... components) {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
