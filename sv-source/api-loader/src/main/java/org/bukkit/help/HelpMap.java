package org.bukkit.help;

import java.util.Collection;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface HelpMap {
    @Nullable
    HelpTopic getHelpTopic(@NotNull String var1);

    @NotNull
    Collection<HelpTopic> getHelpTopics();

    void addTopic(@NotNull HelpTopic var1);

    void clear();

    void registerHelpTopicFactory(@NotNull Class<?> var1, @NotNull HelpTopicFactory<?> var2);

    @NotNull
    List<String> getIgnoredPlugins();
}
