package io.papermc.paper.command.brigadier.argument.resolvers.selector;

import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface PlayerSelectorArgumentResolver extends SelectorArgumentResolver<List<Player>> {
}
