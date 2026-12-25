package org.bukkit.conversations;

import java.util.EventListener;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public interface ConversationAbandonedListener extends EventListener {
    void conversationAbandoned(@NotNull ConversationAbandonedEvent var1);
}
