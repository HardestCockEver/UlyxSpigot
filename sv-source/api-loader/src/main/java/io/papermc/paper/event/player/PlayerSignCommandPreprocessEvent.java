package io.papermc.paper.event.player;

import java.util.Set;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.NullMarked;

@NullMarked
public class PlayerSignCommandPreprocessEvent extends PlayerCommandPreprocessEvent {
    private final Sign sign;
    private final Side side;

    @Internal
    public PlayerSignCommandPreprocessEvent(Player player, String message, Set<Player> recipients, Sign sign, Side side) {
        super(player, message, recipients);
        this.sign = sign;
        this.side = side;
    }

    public Sign getSign() {
        return this.sign;
    }

    public Side getSide() {
        return this.side;
    }
}
