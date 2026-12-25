package io.papermc.paper.command.brigadier;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.ApiStatus.NonExtendable;
import org.jspecify.annotations.Nullable;

@NonExtendable
public interface CommandSourceStack {
    Location getLocation();

    CommandSender getSender();

    @Nullable Entity getExecutor();

    CommandSourceStack withLocation(Location var1);

    CommandSourceStack withExecutor(Entity var1);
}
