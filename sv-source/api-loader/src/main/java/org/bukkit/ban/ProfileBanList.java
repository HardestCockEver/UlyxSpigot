package org.bukkit.ban;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ProfileBanList extends BanList<PlayerProfile> {
    @Deprecated
    @Nullable
    <E extends BanEntry<? super PlayerProfile>> E addBan(@NotNull PlayerProfile var1, @Nullable String var2, @Nullable Date var3, @Nullable String var4);

    @Nullable
    BanEntry<PlayerProfile> addBan(@NotNull PlayerProfile var1, @Nullable String var2, @Nullable Date var3, @Nullable String var4);

    @Deprecated
    @Nullable
    <E extends BanEntry<? super PlayerProfile>> E getBanEntry(@NotNull PlayerProfile var1);

    @Deprecated
    boolean isBanned(@NotNull PlayerProfile var1);

    @Deprecated
    void pardon(@NotNull PlayerProfile var1);

    @Deprecated
    @Nullable
    <E extends BanEntry<? super PlayerProfile>> E addBan(@NotNull PlayerProfile var1, @Nullable String var2, @Nullable Instant var3, @Nullable String var4);

    @Deprecated
    @Nullable
    <E extends BanEntry<? super PlayerProfile>> E addBan(@NotNull PlayerProfile var1, @Nullable String var2, @Nullable Duration var3, @Nullable String var4);
}
