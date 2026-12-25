package io.papermc.paper.command.brigadier.argument.resolvers;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.util.Collection;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface PlayerProfileListResolver extends ArgumentResolver<Collection<PlayerProfile>> {
}
