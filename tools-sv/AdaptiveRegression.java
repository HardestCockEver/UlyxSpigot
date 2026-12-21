package org.ulyxspigot.ulyxspigot;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.server.Bootstrap;
import org.ulyxspigot.ulyxspigot.network.MetadataWindow;

public final class AdaptiveRegression {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var a = new MetadataWindow();
        var b = new MetadataWindow();
        var flags = new DataValue<>(0, EntityDataSerializers.BYTE, (byte) 1);
        var update = new ClientboundSetEntityDataPacket(3, List.of(flags));
        check(!a.duplicate(update, 1, true));
        check(a.duplicate(new ClientboundSetEntityDataPacket(3, List.of(flags)), 1, true));
        check(!b.duplicate(update, 1, true));
        check(!a.duplicate(update, 2, true));
        check(!a.duplicate(new ClientboundSetEntityDataPacket(4, List.of(flags)), 2, true));
        check(!a.duplicate(update, 2, true));
        check(!a.duplicate(update, 2, false));
        check(!a.duplicate(update, 2, true));
        var changed = new ClientboundSetEntityDataPacket(3, List.of(new DataValue<>(0, EntityDataSerializers.BYTE, (byte) 2)));
        check(!a.duplicate(changed, 2, true));
        check(!a.duplicate(update, 2, true));
        var unsupported = new ClientboundSetEntityDataPacket(3, List.of(new DataValue<>(7, EntityDataSerializers.INT, 5)));
        check(!a.duplicate(unsupported, 2, true) && !a.duplicate(unsupported, 2, true));
        check(!a.duplicate(update, 2, true));
        int far = 0, moving = 0, busy = 0, overloaded = 0;
        for (int i = 0; i < 120; i++) {
            check(AdaptiveWork.trackingSlot(i, 900, 0));
            check(AdaptiveWork.trackingSlot(i, 4096, 0.1));
            if (AdaptiveWork.trackingSlot(i, 4096, 0)) far++;
            if (AdaptiveWork.trackingSlot(i, 4096, 0.005)) moving++;
            check(!AdaptiveWork.deferPhase(2 * i, 44_999_999L));
            if (!AdaptiveWork.deferPhase(2 * i, 46_000_000L)) busy++;
            if (!AdaptiveWork.deferPhase(2 * i, 55_000_000L)) overloaded++;
        }
        check(far == 40 && moving == 60 && busy == 60 && overloaded == 30);
        int queue = 1000;
        for (int ticks = 0; queue > 0; ticks++) {
            int allowed = AdaptiveWork.chunkLimit(queue);
            check(allowed > 0 && allowed <= 8 && ticks < 200);
            queue -= Math.min(allowed, queue);
        }
        System.out.println("PASS: viewer and tick isolation, metadata changes, movement cadence, AI load and queue progress");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
