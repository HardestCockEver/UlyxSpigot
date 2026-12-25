package io.papermc.paper.command.brigadier.argument.resolvers.selector;

import java.util.List;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.ApiStatus.NonExtendable;

@NonExtendable
public interface EntitySelectorArgumentResolver extends SelectorArgumentResolver<List<Entity>> {
}
