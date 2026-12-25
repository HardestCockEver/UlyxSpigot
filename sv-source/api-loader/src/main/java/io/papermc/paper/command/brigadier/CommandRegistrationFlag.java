package io.papermc.paper.command.brigadier;

import org.jetbrains.annotations.ApiStatus.Internal;

@Internal
public enum CommandRegistrationFlag {
    @Deprecated(since = "1.21.4")
    FLATTEN_ALIASES,
    @Deprecated(since = "1.21.6", forRemoval = true)
    SERVER_ONLY;
}
