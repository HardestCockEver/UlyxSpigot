package io.papermc.paper.connection;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.jspecify.annotations.Nullable;

public interface PlayerLoginConnection extends ReadablePlayerCookieConnection {
    @Nullable PlayerProfile getAuthenticatedProfile();

    @Nullable PlayerProfile getUnsafeProfile();
}
