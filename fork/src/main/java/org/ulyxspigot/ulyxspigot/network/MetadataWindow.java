package org.ulyxspigot.ulyxspigot.network;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;

/** One entry per connection. Any intervening packet invalidates the comparison. */
public final class MetadataWindow {
    private volatile net.minecraft.network.syncher.SynchedEntityData.DataValue<?> last;
    private int entityId;
    private int tick;

    public boolean duplicate(Packet<?> packet, int now, boolean eligible) {
        var previous = last;
        if (!eligible || !(packet instanceof ClientboundSetEntityDataPacket data)
            || data.packedItems().size() != 1 || !safe(data)) {
            if (previous != null) last = null;
            return false;
        }
        var value = data.packedItems().getFirst();
        if (tick == now && previous != null && entityId == data.id() && previous.equals(value)) return true;
        tick = now;
        entityId = data.id();
        last = value;
        return false;
    }

    private static boolean safe(ClientboundSetEntityDataPacket data) {
        var value = data.packedItems().getFirst();
        return switch (value.id()) {
            case 0 -> value.serializer() == EntityDataSerializers.BYTE;
            case 3, 4, 5 -> value.serializer() == EntityDataSerializers.BOOLEAN;
            default -> false;
        };
    }
}
