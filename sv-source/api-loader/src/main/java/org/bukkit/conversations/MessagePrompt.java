package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public abstract class MessagePrompt implements Prompt {
    @Override
    public boolean blocksForInput(@NotNull ConversationContext context) {
        return false;
    }

    @Nullable
    @Override
    public Prompt acceptInput(@NotNull ConversationContext context, @Nullable String input) {
        return this.getNextPrompt(context);
    }

    @Nullable
    protected abstract Prompt getNextPrompt(@NotNull ConversationContext var1);
}
