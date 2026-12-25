package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public interface ConversationCanceller extends Cloneable {
    void setConversation(@NotNull Conversation var1);

    boolean cancelBasedOnInput(@NotNull ConversationContext var1, @NotNull String var2);

    @NotNull
    ConversationCanceller clone();
}
