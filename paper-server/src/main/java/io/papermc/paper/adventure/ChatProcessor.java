package io.papermc.paper.adventure;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.chat.ChatRenderer.Default;
import io.papermc.paper.chat.ChatRenderer.ViewerUnaware;
import io.papermc.paper.event.player.AbstractChatEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.ChatEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IllegalFormatException;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.audience.ForwardingAudience.Single;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.minecraft.ChatFormatting;
import net.minecraft.Optionull;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.chat.ChatType.Bound;
import net.minecraft.network.chat.PlayerChatMessage.AdventureView;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.LazyPlayerSet;
import org.bukkit.craftbukkit.util.Waitable;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerChatEvent;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;
import org.checkerframework.framework.qual.DefaultQualifier;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

@DefaultQualifier(NonNull.class)
public final class ChatProcessor {
    static final ResourceKey<ChatType> PAPER_RAW = ResourceKey.create(Registries.CHAT_TYPE, Identifier.fromNamespaceAndPath("paper", "raw"));
    static final String DEFAULT_LEGACY_FORMAT = "<%1$s> %2$s";
    final MinecraftServer server;
    final ServerPlayer player;
    final PlayerChatMessage message;
    final boolean async;
    final String craftbukkit$originalMessage;
    final net.kyori.adventure.text.Component paper$originalMessage;
    final OutgoingChatMessage outgoing;
    static final int MESSAGE_CHANGED = 1;
    static final int FORMAT_CHANGED = 2;
    static final int SENDER_CHANGED = 3;
    private final BitSet flags = new BitSet(3);

    public ChatProcessor(MinecraftServer server, ServerPlayer player, PlayerChatMessage message, boolean async) {
        this.server = server;
        this.player = player;
        this.message = message;
        this.async = async;
        this.craftbukkit$originalMessage = message.unsignedContent() != null
            ? LegacyComponentSerializer.legacySection().serialize(PaperAdventure.asAdventure(message.unsignedContent()))
            : message.signedContent();
        this.paper$originalMessage = PaperAdventure.asAdventure(this.message.decoratedContent());
        this.outgoing = OutgoingChatMessage.create(this.message);
    }

    public void process() {
        boolean listenersOnAsyncEvent = canYouHearMe(AsyncPlayerChatEvent.getHandlerList());
        boolean listenersOnSyncEvent = canYouHearMe(PlayerChatEvent.getHandlerList());
        if (!listenersOnAsyncEvent && !listenersOnSyncEvent) {
            this.processModern(defaultRenderer(), new LazyChatAudienceSet(this.server), this.paper$originalMessage, this.player.getBukkitEntity(), false);
        } else {
            CraftPlayer player = this.player.getBukkitEntity();
            AsyncPlayerChatEvent asyncChatEvent = new AsyncPlayerChatEvent(this.async, player, this.craftbukkit$originalMessage, new LazyPlayerSet(this.server));
            this.post(asyncChatEvent);
            if (listenersOnSyncEvent) {
                final PlayerChatEvent chatEvent = new PlayerChatEvent(
                    player, asyncChatEvent.getMessage(), asyncChatEvent.getFormat(), asyncChatEvent.getRecipients()
                );
                chatEvent.setCancelled(asyncChatEvent.isCancelled());
                this.queueIfAsyncOrRunImmediately(new Waitable<Void>() {
                    protected Void evaluate() {
                        ChatProcessor.this.post(chatEvent);
                        return null;
                    }
                });
                this.readLegacyModifications(chatEvent.getMessage(), chatEvent.getFormat(), chatEvent.getPlayer());
                this.processModern(
                    this.modernRenderer(chatEvent.getFormat()),
                    this.viewersFromLegacy(chatEvent.getRecipients()),
                    this.modernMessage(chatEvent.getMessage()),
                    chatEvent.getPlayer(),
                    chatEvent.isCancelled()
                );
            } else {
                this.readLegacyModifications(asyncChatEvent.getMessage(), asyncChatEvent.getFormat(), asyncChatEvent.getPlayer());
                this.processModern(
                    this.modernRenderer(asyncChatEvent.getFormat()),
                    this.viewersFromLegacy(asyncChatEvent.getRecipients()),
                    this.modernMessage(asyncChatEvent.getMessage()),
                    asyncChatEvent.getPlayer(),
                    asyncChatEvent.isCancelled()
                );
            }
        }
    }

    private ChatRenderer modernRenderer(String format) {
        return (ChatRenderer)(this.flags.get(2) ? legacyRenderer(format) : defaultRenderer());
    }

    private net.kyori.adventure.text.Component modernMessage(String legacyMessage) {
        return (net.kyori.adventure.text.Component)(this.flags.get(1)
            ? LegacyComponentSerializer.legacySection().deserialize(legacyMessage)
            : this.paper$originalMessage);
    }

    private void readLegacyModifications(String message, String format, Player playerSender) {
        this.flags.set(1, !message.equals(this.craftbukkit$originalMessage));
        this.flags.set(2, !format.equals("<%1$s> %2$s"));
        this.flags.set(3, playerSender != this.player.getBukkitEntity());
    }

    private void processModern(
        final ChatRenderer renderer, Set<Audience> viewers, net.kyori.adventure.text.Component message, final Player player, boolean cancelled
    ) {
        final AdventureView signedMessage = this.message.adventureView();
        final AsyncChatEvent ae = new AsyncChatEvent(this.async, player, viewers, renderer, message, this.paper$originalMessage, signedMessage);
        ae.setCancelled(cancelled);
        this.post(ae);
        boolean listenersOnSyncEvent = canYouHearMe(ChatEvent.getHandlerList());
        if (listenersOnSyncEvent) {
            this.queueIfAsyncOrRunImmediately(
                new Waitable<Void>() {
                    protected Void evaluate() {
                        ChatEvent chatEvent = new ChatEvent(
                            player, ae.viewers(), ae.renderer(), ae.message(), ChatProcessor.this.paper$originalMessage, signedMessage
                        );
                        chatEvent.setCancelled(ae.isCancelled());
                        ChatProcessor.this.post(chatEvent);
                        ChatProcessor.this.readModernModifications(chatEvent, renderer);
                        ChatProcessor.this.complete(chatEvent);
                        return null;
                    }
                }
            );
        } else {
            this.readModernModifications(ae, renderer);
            this.complete(ae);
        }
    }

    private void readModernModifications(AbstractChatEvent chatEvent, ChatRenderer originalRenderer) {
        this.flags.set(1, !chatEvent.message().equals(this.paper$originalMessage));
        if (originalRenderer != chatEvent.renderer()) {
            this.flags.set(2, true);
        }
    }

    private void complete(AbstractChatEvent event) {
        if (!event.isCancelled()) {
            CraftPlayer player = (CraftPlayer)event.getPlayer();
            net.kyori.adventure.text.Component displayName = displayName(player);
            net.kyori.adventure.text.Component message = event.message();
            ChatRenderer renderer = event.renderer();
            Set<Audience> viewers = event.viewers();
            ResourceKey<ChatType> chatTypeKey = renderer instanceof Default ? ChatType.CHAT : PAPER_RAW;
            Bound chatType = ChatType.bind(chatTypeKey, this.player.level().registryAccess(), PaperAdventure.asVanilla(displayName(player)));
            ChatProcessor.OutgoingChat outgoingChat = (ChatProcessor.OutgoingChat)(viewers instanceof LazyChatAudienceSet lazyAudienceSet
                    && lazyAudienceSet.isLazy()
                ? new ChatProcessor.ServerOutgoingChat()
                : new ChatProcessor.ViewersOutgoingChat());
            if (this.flags.get(2)) {
                if (renderer instanceof ViewerUnaware unaware) {
                    outgoingChat.sendFormatChangedViewerUnaware(
                        player, PaperAdventure.asVanilla(unaware.render(player, displayName, message)), viewers, chatType
                    );
                } else {
                    outgoingChat.sendFormatChangedViewerAware(player, displayName, message, renderer, viewers, chatType);
                }
            } else if (this.flags.get(1)) {
                if (!(renderer instanceof ViewerUnaware unaware)) {
                    throw new IllegalStateException("BUG: This should be a ViewerUnaware renderer at this point");
                }

                net.kyori.adventure.text.Component renderedComponent = chatTypeKey == ChatType.CHAT ? message : unaware.render(player, displayName, message);
                outgoingChat.sendMessageChanged(player, PaperAdventure.asVanilla(renderedComponent), viewers, chatType);
            } else {
                outgoingChat.sendOriginal(player, viewers, chatType);
            }
        }
    }

    private Set<Audience> viewersFromLegacy(Set<Player> recipients) {
        if (recipients instanceof LazyPlayerSet lazyPlayerSet && lazyPlayerSet.isLazy()) {
            return new LazyChatAudienceSet(this.server);
        } else {
            HashSet<Audience> viewers = new HashSet<>(recipients);
            viewers.add(this.server.console);
            return viewers;
        }
    }

    static String legacyDisplayName(CraftPlayer player) {
        return ((CraftWorld)player.getWorld()).getHandle().paperConfig().scoreboards.useVanillaWorldScoreboardNameColoring
            ? LegacyComponentSerializer.legacySection().serialize(player.teamDisplayName()) + ChatFormatting.RESET
            : player.getDisplayName();
    }

    static net.kyori.adventure.text.Component displayName(CraftPlayer player) {
        return ((CraftWorld)player.getWorld()).getHandle().paperConfig().scoreboards.useVanillaWorldScoreboardNameColoring
            ? player.teamDisplayName()
            : player.displayName();
    }

    private static Default defaultRenderer() {
        return (Default)ChatRenderer.defaultRenderer();
    }

    private static ChatRenderer legacyRenderer(String format) {
        return (ChatRenderer)("<%1$s> %2$s".equals(format)
            ? defaultRenderer()
            : ChatRenderer.viewerUnaware(
                (player, sourceDisplayName, message) -> LegacyComponentSerializer.legacySection()
                    .deserialize(legacyFormat(format, player, LegacyComponentSerializer.legacySection().serialize(message)))
            ));
    }

    static String legacyFormat(String format, Player player, String message) {
        String playerDisplayName = legacyDisplayName((CraftPlayer)player);
        String targetFormat = UlyxConfig.isFixesFixPluginPlaceholderExploits() ? sanitizeLegacyChatFormat(format) : format;

        try {
            return String.format(targetFormat, playerDisplayName, message);
        } catch (IllegalFormatException var6) {
            if (!UlyxConfig.isFixesFixPluginPlaceholderExploits()) {
                throw var6;
            } else {
                return String.format(sanitizeLegacyChatFormat(format), playerDisplayName, message);
            }
        }
    }

    private static String sanitizeLegacyChatFormat(String format) {
        StringBuilder sanitized = new StringBuilder(format.length() + 8);

        for (int i = 0; i < format.length(); i++) {
            char c = format.charAt(i);
            if (c != '%') {
                sanitized.append(c);
            } else if (i + 1 >= format.length()) {
                sanitized.append("%%");
            } else {
                char next = format.charAt(i + 1);
                if (next == '%') {
                    sanitized.append("%%");
                    i++;
                } else {
                    int j = i + 1;

                    while (j < format.length() && Character.isDigit(format.charAt(j))) {
                        j++;
                    }

                    if (j > i + 1 && j < format.length() && format.charAt(j) == '$') {
                        j++;
                    } else if (j > i + 1) {
                        sanitized.append("%%");
                        continue;
                    }

                    if (j < format.length() && format.charAt(j) == 's') {
                        sanitized.append(format, i, j + 1);
                        i = j;
                    } else {
                        sanitized.append("%%");
                    }
                }
            }
        }

        return sanitized.toString();
    }

    private void queueIfAsyncOrRunImmediately(Waitable<Void> waitable) {
        if (this.async) {
            this.server.processQueue.add(waitable);
        } else {
            waitable.run();
        }

        try {
            waitable.get();
        } catch (InterruptedException var3) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException var4) {
            throw new RuntimeException("Exception processing chat", var4.getCause());
        }
    }

    private void post(Event event) {
        this.server.server.getPluginManager().callEvent(event);
    }

    static boolean canYouHearMe(HandlerList handlers) {
        return handlers.getRegisteredListeners().length > 0;
    }

    interface OutgoingChat {
        default void sendFormatChangedViewerUnaware(CraftPlayer player, Component renderedMessage, Set<Audience> viewers, Bound chatType) {
            this.sendMessageChanged(player, renderedMessage, viewers, chatType);
        }

        void sendFormatChangedViewerAware(
            CraftPlayer var1,
            net.kyori.adventure.text.Component var2,
            net.kyori.adventure.text.Component var3,
            ChatRenderer var4,
            Set<Audience> var5,
            Bound var6
        );

        void sendMessageChanged(CraftPlayer var1, Component var2, Set<Audience> var3, Bound var4);

        void sendOriginal(CraftPlayer var1, Set<Audience> var2, Bound var3);
    }

    final class ServerOutgoingChat implements ChatProcessor.OutgoingChat {
        @Override
        public void sendFormatChangedViewerAware(
            CraftPlayer player,
            net.kyori.adventure.text.Component displayName,
            net.kyori.adventure.text.Component message,
            ChatRenderer renderer,
            Set<Audience> viewers,
            Bound chatType
        ) {
            ChatProcessor.this.server
                .getPlayerList()
                .broadcastChatMessage(
                    ChatProcessor.this.message,
                    ChatProcessor.this.player,
                    chatType,
                    viewer -> PaperAdventure.asVanilla(renderer.render(player, displayName, message, viewer))
                );
        }

        @Override
        public void sendMessageChanged(CraftPlayer player, Component renderedMessage, Set<Audience> viewers, Bound chatType) {
            ChatProcessor.this.server
                .getPlayerList()
                .broadcastChatMessage(ChatProcessor.this.message.withUnsignedContent(renderedMessage), ChatProcessor.this.player, chatType);
        }

        @Override
        public void sendOriginal(CraftPlayer player, Set<Audience> viewers, Bound chatType) {
            ChatProcessor.this.server.getPlayerList().broadcastChatMessage(ChatProcessor.this.message, ChatProcessor.this.player, chatType);
        }
    }

    final class ViewersOutgoingChat implements ChatProcessor.OutgoingChat {
        private static final Map<String, net.kyori.adventure.chat.ChatType> BUILT_IN_CHAT_TYPES = (Map<String, net.kyori.adventure.chat.ChatType>)Util.make(
            () -> {
                Map<String, net.kyori.adventure.chat.ChatType> map = new HashMap<>();

                for (Field declaredField : net.kyori.adventure.chat.ChatType.class.getDeclaredFields()) {
                    if (Modifier.isStatic(declaredField.getModifiers()) && declaredField.getType().equals(ChatType.class)) {
                        try {
                            net.kyori.adventure.chat.ChatType type = (net.kyori.adventure.chat.ChatType)declaredField.get(null);
                            map.put(type.key().asString(), type);
                        } catch (ReflectiveOperationException var6) {
                        }
                    }
                }

                return map;
            }
        );

        @Override
        public void sendFormatChangedViewerAware(
            CraftPlayer player,
            net.kyori.adventure.text.Component displayName,
            net.kyori.adventure.text.Component message,
            ChatRenderer renderer,
            Set<Audience> viewers,
            Bound chatType
        ) {
            this.broadcastToViewers(viewers, chatType, v -> PaperAdventure.asVanilla(renderer.render(player, displayName, message, v)));
        }

        @Override
        public void sendMessageChanged(CraftPlayer player, Component renderedMessage, Set<Audience> viewers, Bound chatType) {
            this.broadcastToViewers(viewers, chatType, $ -> renderedMessage);
        }

        @Override
        public void sendOriginal(CraftPlayer player, Set<Audience> viewers, Bound chatType) {
            this.broadcastToViewers(viewers, chatType, null);
        }

        private void broadcastToViewers(Collection<Audience> viewers, Bound chatType, Function<Audience, Component> msgFunction) {
            for (Audience viewer : viewers) {
                if (acceptsNative(viewer)) {
                    this.sendNative(viewer, chatType, msgFunction);
                } else {
                    Component unsigned = (Component)Optionull.map(msgFunction, f -> (Component)f.apply(viewer));
                    PlayerChatMessage msg = unsigned == null ? ChatProcessor.this.message : ChatProcessor.this.message.withUnsignedContent(unsigned);
                    viewer.sendMessage(msg.adventureView(), this.adventure(chatType));
                }
            }
        }

        private net.kyori.adventure.chat.ChatType.Bound adventure(Bound chatType) {
            String stringKey = Objects.requireNonNull(
                    ((ResourceKey)chatType.chatType().unwrapKey().orElseThrow()).identifier(),
                    () -> "No key for '%s' in CHAT_TYPE registry.".formatted(chatType)
                )
                .toString();
            net.kyori.adventure.chat.ChatType adventure = BUILT_IN_CHAT_TYPES.get(stringKey);
            if (adventure == null) {
                adventure = net.kyori.adventure.chat.ChatType.chatType(Key.key(stringKey));
            }

            return adventure.bind(
                PaperAdventure.asAdventure(chatType.name()), chatType.targetName().<ComponentLike>map(PaperAdventure::asAdventure).orElse(null)
            );
        }

        private static boolean acceptsNative(Audience viewer) {
            if (viewer instanceof Player || viewer instanceof ConsoleCommandSender) {
                return true;
            } else {
                return viewer instanceof Single single ? acceptsNative(single.audience()) : false;
            }
        }

        private void sendNative(Audience viewer, Bound chatType, @Nullable Function<Audience, Component> msgFunction) {
            if (viewer instanceof ConsoleCommandSender) {
                this.sendToServer(chatType, msgFunction);
            } else if (viewer instanceof CraftPlayer craftPlayer) {
                craftPlayer.getHandle()
                    .sendChatMessage(
                        ChatProcessor.this.outgoing,
                        ChatProcessor.this.player.shouldFilterMessageTo(craftPlayer.getHandle()),
                        chatType,
                        (Component)Optionull.map(msgFunction, f -> (Component)f.apply(viewer))
                    );
            } else {
                if (!(viewer instanceof Single single)) {
                    throw new IllegalStateException("Should only be a Player or Console or ForwardingAudience.Single pointing to one!");
                }

                this.sendNative(single.audience(), chatType, msgFunction);
            }
        }

        private void sendToServer(Bound chatType, @Nullable Function<Audience, Component> msgFunction) {
            PlayerChatMessage toConsoleMessage = msgFunction == null
                ? ChatProcessor.this.message
                : ChatProcessor.this.message.withUnsignedContent(msgFunction.apply(ChatProcessor.this.server.console));
            ChatProcessor.this.server
                .logChatMessage(
                    toConsoleMessage.decoratedContent(),
                    chatType,
                    ChatProcessor.this.server.getPlayerList().verifyChatTrusted(toConsoleMessage) ? null : "Not Secure"
                );
        }
    }
}
