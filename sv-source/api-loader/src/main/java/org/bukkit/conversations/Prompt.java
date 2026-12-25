package org.bukkit.conversations;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Deprecated(forRemoval = true)
public interface Prompt extends Cloneable {
    Prompt END_OF_CONVERSATION = null;

    @NotNull
    String getPromptText(@NotNull ConversationContext var1);

    boolean blocksForInput(@NotNull ConversationContext var1);

    @Nullable
    Prompt acceptInput(@NotNull ConversationContext var1, @Nullable String var2);
}
