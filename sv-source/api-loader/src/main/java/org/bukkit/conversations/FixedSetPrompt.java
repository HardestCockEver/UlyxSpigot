package org.bukkit.conversations;

import com.google.common.base.Joiner;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = true)
public abstract class FixedSetPrompt extends ValidatingPrompt {
    protected List<String> fixedSet;

    public FixedSetPrompt(@NotNull String... fixedSet) {
        this.fixedSet = Arrays.asList(fixedSet);
    }

    private FixedSetPrompt() {
    }

    @Override
    protected boolean isInputValid(@NotNull ConversationContext context, @NotNull String input) {
        return this.fixedSet.contains(input);
    }

    @NotNull
    protected String formatFixedSet() {
        return "[" + Joiner.on(", ").join(this.fixedSet) + "]";
    }
}
