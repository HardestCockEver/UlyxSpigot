package org.bukkit.conversations;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Obsolete;

@Deprecated(forRemoval = true)
public interface Conversable {
    boolean isConversing();

    void acceptConversationInput(@NotNull String var1);

    boolean beginConversation(@NotNull Conversation var1);

    void abandonConversation(@NotNull Conversation var1);

    void abandonConversation(@NotNull Conversation var1, @NotNull ConversationAbandonedEvent var2);

    @Obsolete
    void sendRawMessage(@NotNull String var1);

    @Deprecated
    void sendRawMessage(@Nullable UUID var1, @NotNull String var2);
}
