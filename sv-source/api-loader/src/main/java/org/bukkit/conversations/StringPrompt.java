package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public abstract class StringPrompt implements Prompt {
    @Override
    public boolean blocksForInput(@NotNull ConversationContext context) {
        return true;
    }
}
