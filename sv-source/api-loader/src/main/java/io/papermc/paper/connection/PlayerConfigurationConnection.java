package io.papermc.paper.connection;

import com.destroystokyo.paper.profile.PlayerProfile;
import net.kyori.adventure.audience.Audience;

public interface PlayerConfigurationConnection extends PlayerCommonConnection {
    Audience getAudience();

    PlayerProfile getProfile();

    void clearChat();

    void completeReconfiguration();
}
