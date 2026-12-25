package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public interface ConversationPrefix {
    @NotNull
    String getPrefix(@NotNull ConversationContext var1);
}
