import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.flush.FlushConsolidationHandler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import org.ulyxspigot.ulyxspigot.async.UlyxAsyncPacketSending;

/** Run on the rebuilt server classpath with its normal runtime libraries. */
public final class PacketRegression {
    public static void main(String[] args) {
        try {
            checkFlushes(false, true, 2);
            checkFlushes(true, false, 2);
            checkFlushes(true, true, 1);
            checkWriteBoundaries();
        } finally {
            UlyxAsyncPacketSending.shutdown();
        }
        System.out.println("PASS: opt-in Netty flush consolidation, FIFO writes, control flushes and callback boundaries");
    }

    private static void checkFlushes(boolean enabled, boolean paperConsolidates, int expectedFlushes) {
        UlyxAsyncPacketSending.reconfigure(enabled);
        var transport = new RecordingTransport();
        var channel = newChannel(transport, paperConsolidates);
        try {
            var first = position(1);
            var second = position(2);
            runBurst(channel, () -> {
                channel.pipeline().writeAndFlush(first, channel.voidPromise());
                channel.pipeline().writeAndFlush(second, channel.voidPromise());
                expect(transport.flushes == (expectedFlushes == 1 ? 0 : 2), "Unexpected synchronous flush count");
            });
            expect(transport.flushes == expectedFlushes, "Unexpected transport flush count");
            expect(transport.writes.equals(List.of(first, second)), "Writes were reordered");
            expect(channel.readOutbound() == first && channel.readOutbound() == second && channel.readOutbound() == null,
                "Unexpected outbound messages");
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    private static void checkWriteBoundaries() {
        UlyxAsyncPacketSending.reconfigure(true);
        var transport = new RecordingTransport();
        var channel = newChannel(transport, true);
        try {
            var first = position(1);
            var control = new ClientboundKeepAlivePacket(2);
            var beforeCallback = position(3);
            var writeOnly = position(4);
            var callbacks = new ArrayList<Boolean>();
            var callback = channel.newPromise();
            callback.addListener(result -> callbacks.add(result.isSuccess() && channel.eventLoop().inEventLoop()));

            runBurst(channel, () -> {
                channel.pipeline().writeAndFlush(first, channel.voidPromise());
                expect(transport.flushes == 0, "Gameplay flush was not deferred");
                channel.pipeline().writeAndFlush(control, channel.voidPromise());
                expect(transport.flushes == 2, "Control packet did not flush immediately");

                channel.pipeline().writeAndFlush(beforeCallback, channel.voidPromise());
                channel.pipeline().write(writeOnly, callback);
                expect(!callback.isDone(), "A write-only packet inherited a pending flush");
            });
            expect(!callback.isDone(), "A scheduled flush completed a later write-only packet");
            expect(transport.writes.equals(List.of(first, control, beforeCallback, writeOnly)), "Mixed writes were reordered");
            channel.flush();
            expect(callbacks.equals(List.of(true)), "Expected one successful callback on the event loop");

            runBurst(channel, () -> {
                channel.pipeline().writeAndFlush(position(5), channel.voidPromise());
                var writeAndFlush = channel.newPromise();
                channel.pipeline().writeAndFlush(position(6), writeAndFlush);
                expect(writeAndFlush.isSuccess(), "Callback-bearing writeAndFlush was deferred");
            });

            UlyxAsyncPacketSending.reconfigure(false);
            runBurst(channel, () -> {
                int before = transport.flushes;
                channel.pipeline().writeAndFlush(position(7), channel.voidPromise());
                expect(transport.flushes == before + 1, "An existing channel kept batching after disable");
            });
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    private static ClientboundMoveEntityPacket.Pos position(int entityId) {
        return new ClientboundMoveEntityPacket.Pos(entityId, (short) 0, (short) 0, (short) 0, true);
    }

    private static EmbeddedChannel newChannel(RecordingTransport transport, boolean paperConsolidates) {
        var channel = new EmbeddedChannel(transport);
        if (paperConsolidates) {
            channel.pipeline().addLast(new FlushConsolidationHandler());
        }
        channel.pipeline().addLast("packet_handler", new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                if (msg instanceof Runnable burst) {
                    burst.run();
                    promise.setSuccess();
                } else {
                    ctx.write(msg, promise);
                }
            }
        });
        UlyxAsyncPacketSending.installIfEnabled(channel);
        channel.runPendingTasks();
        return channel;
    }

    private static void runBurst(EmbeddedChannel channel, Runnable burst) {
        // One outer channel call keeps EmbeddedChannel from draining tasks between the writes.
        channel.write(burst).syncUninterruptibly();
        channel.checkException();
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class RecordingTransport extends ChannelOutboundHandlerAdapter {
        private final List<Object> writes = new ArrayList<>();
        private int flushes;

        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
            this.writes.add(msg);
            ctx.write(msg, promise);
        }

        @Override
        public void flush(ChannelHandlerContext ctx) {
            ++this.flushes;
            ctx.flush();
        }
    }
}
