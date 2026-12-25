package org.bukkit.conversations;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public class ConversationFactory {
    protected Plugin plugin;
    protected boolean isModal;
    protected boolean localEchoEnabled;
    protected ConversationPrefix prefix;
    protected Prompt firstPrompt;
    protected Map<Object, Object> initialSessionData;
    protected String playerOnlyMessage;
    protected List<ConversationCanceller> cancellers;
    protected List<ConversationAbandonedListener> abandonedListeners;

    public ConversationFactory(@NotNull Plugin plugin) {
        this.plugin = plugin;
        this.isModal = true;
        this.localEchoEnabled = true;
        this.prefix = new NullConversationPrefix();
        this.firstPrompt = Prompt.END_OF_CONVERSATION;
        this.initialSessionData = new HashMap<>();
        this.playerOnlyMessage = null;
        this.cancellers = new ArrayList<>();
        this.abandonedListeners = new ArrayList<>();
    }

    @NotNull
    public ConversationFactory withModality(boolean modal) {
        this.isModal = modal;
        return this;
    }

    @NotNull
    public ConversationFactory withLocalEcho(boolean localEchoEnabled) {
        this.localEchoEnabled = localEchoEnabled;
        return this;
    }

    @NotNull
    public ConversationFactory withPrefix(@NotNull ConversationPrefix prefix) {
        this.prefix = prefix;
        return this;
    }

    @NotNull
    public ConversationFactory withTimeout(int timeoutSeconds) {
        return this.withConversationCanceller(new InactivityConversationCanceller(this.plugin, timeoutSeconds));
    }

    @NotNull
    public ConversationFactory withFirstPrompt(@Nullable Prompt firstPrompt) {
        this.firstPrompt = firstPrompt;
        return this;
    }

    @NotNull
    public ConversationFactory withInitialSessionData(@NotNull Map<Object, Object> initialSessionData) {
        this.initialSessionData = initialSessionData;
        return this;
    }

    @NotNull
    public ConversationFactory withEscapeSequence(@NotNull String escapeSequence) {
        return this.withConversationCanceller(new ExactMatchConversationCanceller(escapeSequence));
    }

    @NotNull
    public ConversationFactory withConversationCanceller(@NotNull ConversationCanceller canceller) {
        this.cancellers.add(canceller);
        return this;
    }

    @NotNull
    public ConversationFactory thatExcludesNonPlayersWithMessage(@Nullable String playerOnlyMessage) {
        this.playerOnlyMessage = playerOnlyMessage;
        return this;
    }

    @NotNull
    public ConversationFactory addConversationAbandonedListener(@NotNull ConversationAbandonedListener listener) {
        this.abandonedListeners.add(listener);
        return this;
    }

    @NotNull
    public Conversation buildConversation(@NotNull Conversable forWhom) {
        if (this.playerOnlyMessage != null && !(forWhom instanceof Player)) {
            return new Conversation(this.plugin, forWhom, new ConversationFactory.NotPlayerMessagePrompt());
        } else {
            Map<Object, Object> copiedInitialSessionData = new HashMap<>();
            copiedInitialSessionData.putAll(this.initialSessionData);
            Conversation conversation = new Conversation(this.plugin, forWhom, this.firstPrompt, copiedInitialSessionData);
            conversation.setModal(this.isModal);
            conversation.setLocalEchoEnabled(this.localEchoEnabled);
            conversation.setPrefix(this.prefix);

            for (ConversationCanceller canceller : this.cancellers) {
                conversation.addConversationCanceller(canceller.clone());
            }

            for (ConversationAbandonedListener listener : this.abandonedListeners) {
                conversation.addConversationAbandonedListener(listener);
            }

            return conversation;
        }
    }

    private class NotPlayerMessagePrompt extends MessagePrompt {
        @NotNull
        @Override
        public String getPromptText(@NotNull ConversationContext context) {
            return ConversationFactory.this.playerOnlyMessage;
        }

        @Nullable
        @Override
        protected Prompt getNextPrompt(@NotNull ConversationContext context) {
            return Prompt.END_OF_CONVERSATION;
        }
    }
}
