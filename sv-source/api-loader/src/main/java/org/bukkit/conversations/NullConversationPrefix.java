package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public class NullConversationPrefix implements ConversationPrefix {
    @NotNull
    @Override
    public String getPrefix(@NotNull ConversationContext context) {
        return "";
    }
}
