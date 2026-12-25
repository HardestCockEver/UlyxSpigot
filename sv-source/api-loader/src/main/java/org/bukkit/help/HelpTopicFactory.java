package org.bukkit.help;

import org.bukkit.command.Command;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface HelpTopicFactory<TCommand extends Command> {
    @Nullable
    HelpTopic createTopic(@NotNull TCommand var1);
}
