package org.bukkit;

import java.net.URI;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus.Experimental;

@Experimental
public interface ServerLinks {
    @Nullable
    ServerLinks.ServerLink getLink(@NotNull ServerLinks.Type var1);

    @NotNull
    List<ServerLinks.ServerLink> getLinks();

    @NotNull
    ServerLinks.ServerLink setLink(@NotNull ServerLinks.Type var1, @NotNull URI var2);

    @NotNull
    ServerLinks.ServerLink addLink(@NotNull ServerLinks.Type var1, @NotNull URI var2);

    @NotNull
    ServerLinks.ServerLink addLink(@NotNull Component var1, @NotNull URI var2);

    @Deprecated
    @NotNull
    ServerLinks.ServerLink addLink(@NotNull String var1, @NotNull URI var2);

    boolean removeLink(@NotNull ServerLinks.ServerLink var1);

    @NotNull
    ServerLinks copy();

    public interface ServerLink {
        @Nullable
        ServerLinks.Type getType();

        @NotNull
        Component displayName();

        @Deprecated
        @NotNull
        String getDisplayName();

        @NotNull
        URI getUrl();
    }

    public static enum Type {
        REPORT_BUG,
        COMMUNITY_GUIDELINES,
        SUPPORT,
        STATUS,
        FEEDBACK,
        COMMUNITY,
        WEBSITE,
        FORUMS,
        NEWS,
        ANNOUNCEMENTS;
    }
}
