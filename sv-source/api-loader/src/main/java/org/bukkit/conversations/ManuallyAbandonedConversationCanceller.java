package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public class ManuallyAbandonedConversationCanceller implements ConversationCanceller {
    @Override
    public void setConversation(@NotNull Conversation conversation) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean cancelBasedOnInput(@NotNull ConversationContext context, @NotNull String input) {
        throw new UnsupportedOperationException();
    }

    @NotNull
    @Override
    public ConversationCanceller clone() {
        throw new UnsupportedOperationException();
    }
}
