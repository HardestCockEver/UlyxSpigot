package io.papermc.paper.command.brigadier;

import java.util.Collection;
import java.util.Collections;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jspecify.annotations.Nullable;

@FunctionalInterface
public interface BasicCommand {
    @OverrideOnly
    void execute(CommandSourceStack var1, String[] var2);

    @OverrideOnly
    default Collection<String> suggest(CommandSourceStack commandSourceStack, String[] args) {
        return Collections.emptyList();
    }

    @OverrideOnly
    default boolean canUse(CommandSender sender) {
        String permission = this.permission();
        return permission == null || sender.hasPermission(permission);
    }

    @OverrideOnly
    default @Nullable String permission() {
        return null;
    }
}
