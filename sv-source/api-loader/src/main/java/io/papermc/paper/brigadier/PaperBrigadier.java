package io.papermc.paper.brigadier;

import com.mojang.brigadier.Message;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.checkerframework.checker.nullness.qual.NonNull;

@Deprecated(forRemoval = true, since = "1.20.6")
public final class PaperBrigadier {
    private PaperBrigadier() {
        throw new RuntimeException("PaperBrigadier is not to be instantiated!");
    }

    public static @NonNull Message message(@NonNull ComponentLike componentLike) {
        return (Message)MessageComponentSerializer.message().serialize(componentLike.asComponent());
    }

    public static @NonNull Component componentFromMessage(@NonNull Message message) {
        return MessageComponentSerializer.message().deserialize(message);
    }
}
