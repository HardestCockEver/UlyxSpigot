package net.minecraft.server.network;

import com.google.common.collect.Lists;
import com.mojang.logging.LogUtils;
import com.velocitypowered.natives.util.Natives;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelException;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.local.LocalAddress;
import io.netty.handler.codec.haproxy.HAProxyCommand;
import io.netty.handler.codec.haproxy.HAProxyMessage;
import io.netty.handler.codec.haproxy.HAProxyMessageDecoder;
import io.netty.handler.flush.FlushConsolidationHandler;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.util.HashedWheelTimer;
import io.netty.util.Timeout;
import io.netty.util.Timer;
import io.papermc.paper.configuration.GlobalConfiguration;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.SharedConstants;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RateKickingConnection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.spigotmc.SpigotConfig;
import org.ulyxspigot.ulyxspigot.UlyxConfig;

public class ServerConnectionListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    final MinecraftServer server;
    public volatile boolean running;
    private final List<ChannelFuture> channels = Collections.synchronizedList(Lists.newArrayList());
    final List<Connection> connections = Collections.synchronizedList(Lists.newArrayList());
    private final Queue<Connection> pending = new ConcurrentLinkedQueue<>();
    private static final boolean disableFlushConsolidation = Boolean.getBoolean("Paper.disableFlushConsolidate");

    public ServerConnectionListener(MinecraftServer server) {
        this.server = server;
        this.running = true;
    }

    private final void addPending() {
        Connection connection;
        while ((connection = this.pending.poll()) != null) {
            this.connections.add(connection);
            connection.isPending = false;
        }
    }

    public void startTcpServerListener(@Nullable InetAddress address, int port) throws IOException {
        this.startTcpServerListener(new InetSocketAddress(address, port));
    }

    public void startTcpServerListener(SocketAddress address) throws IOException {
        synchronized (this.channels) {
            EventLoopGroupHolder eventLoopGroupHolder = EventLoopGroupHolder.remote(address, this.server.useNativeTransport());
            if (GlobalConfiguration.get().proxies.proxyProtocol) {
                LOGGER.warn("Using HAProxy, please ensure the server port is adequately firewalled.");
            }

            LOGGER.info("Paper: Using " + Natives.compress.getLoadedVariant() + " compression from Velocity.");
            LOGGER.info("Paper: Using " + Natives.cipher.getLoadedVariant() + " cipher from Velocity.");
            this.channels
                .add(
                    ((ServerBootstrap)((ServerBootstrap)((ServerBootstrap)((ServerBootstrap)new ServerBootstrap()
                                        .channel(eventLoopGroupHolder.serverChannelCls()))
                                    .childHandler(
                                        new ChannelInitializer<Channel>() {
                                            protected void initChannel(final Channel channel) {
                                                try {
                                                    channel.config().setOption(ChannelOption.TCP_NODELAY, true);
                                                } catch (ChannelException var5) {
                                                }

                                                if (!ServerConnectionListener.disableFlushConsolidation) {
                                                    channel.pipeline().addFirst(new ChannelHandler[]{new FlushConsolidationHandler()});
                                                }

                                                ChannelPipeline channelPipeline = channel.pipeline().addLast("timeout", new ReadTimeoutHandler(30));
                                                if (ServerConnectionListener.this.server.repliesToStatus()) {
                                                    channelPipeline.addLast("legacy_query", new LegacyQueryHandler(ServerConnectionListener.this.getServer()));
                                                }

                                                Connection.configureSerialization(channelPipeline, PacketFlow.SERVERBOUND, false, null);
                                                int rateLimitPacketsPerSecond = ServerConnectionListener.this.server.getRateLimitPacketsPerSecond();
                                                Connection connection = (Connection)(rateLimitPacketsPerSecond > 0
                                                    ? new RateKickingConnection(rateLimitPacketsPerSecond)
                                                    : new Connection(PacketFlow.SERVERBOUND));
                                                if (GlobalConfiguration.get().proxies.proxyProtocol) {
                                                    channel.pipeline().addAfter("timeout", "haproxy-decoder", new HAProxyMessageDecoder());
                                                    channel.pipeline().addAfter("haproxy-decoder", "haproxy-handler", new ChannelInboundHandlerAdapter() {
                                                        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                                                            if (msg instanceof HAProxyMessage message) {
                                                                if (message.command() == HAProxyCommand.PROXY) {
                                                                    String realaddress = message.sourceAddress();
                                                                    int realport = message.sourcePort();
                                                                    SocketAddress socketaddr = new InetSocketAddress(realaddress, realport);
                                                                    Connection connectionx = (Connection)channel.pipeline().get("packet_handler");
                                                                    connectionx.address = socketaddr;
                                                                    String proxyAddress = message.destinationAddress();
                                                                    int proxyPort = message.destinationPort();
                                                                    connectionx.haProxyAddress = new InetSocketAddress(proxyAddress, proxyPort);
                                                                }
                                                            } else {
                                                                super.channelRead(ctx, msg);
                                                            }
                                                        }
                                                    });
                                                }

                                                ServerConnectionListener.this.pending.add(connection);
                                                connection.configurePacketHandler(channelPipeline);
                                                connection.setListenerForServerboundHandshake(
                                                    new ServerHandshakePacketListenerImpl(ServerConnectionListener.this.server, connection)
                                                );
                                                ChannelInitializeListenerHolder.callListeners(channel);
                                            }
                                        }
                                    )
                                    .group(eventLoopGroupHolder.eventLoopGroup())
                                    .localAddress(address))
                                .option(ChannelOption.TCP_FASTOPEN, UlyxConfig.isNetworkTcpFastOpen() ? 3 : 0))
                            .option(ChannelOption.AUTO_READ, false))
                        .bind()
                        .syncUninterruptibly()
                );
        }
    }

    public void acceptConnections() {
        synchronized (this.channels) {
            for (ChannelFuture future : this.channels) {
                future.channel().config().setAutoRead(true);
            }
        }
    }

    public SocketAddress startMemoryChannel() {
        ChannelFuture channelFuture;
        synchronized (this.channels) {
            channelFuture = ((ServerBootstrap)((ServerBootstrap)new ServerBootstrap().channel(EventLoopGroupHolder.local().serverChannelCls()))
                    .childHandler(
                        new ChannelInitializer<Channel>() {
                            protected void initChannel(Channel channel) {
                                Connection connection = new Connection(PacketFlow.SERVERBOUND);
                                connection.setListenerForServerboundHandshake(
                                    new MemoryServerHandshakePacketListenerImpl(ServerConnectionListener.this.server, connection)
                                );
                                ServerConnectionListener.this.connections.add(connection);
                                ChannelPipeline channelPipeline = channel.pipeline();
                                Connection.configureInMemoryPipeline(channelPipeline, PacketFlow.SERVERBOUND);
                                if (SharedConstants.DEBUG_FAKE_LATENCY_MS > 0) {
                                    channelPipeline.addLast(
                                        "latency",
                                        new ServerConnectionListener.LatencySimulator(
                                            SharedConstants.DEBUG_FAKE_LATENCY_MS, SharedConstants.DEBUG_FAKE_JITTER_MS
                                        )
                                    );
                                }

                                connection.configurePacketHandler(channelPipeline);
                            }
                        }
                    )
                    .group(EventLoopGroupHolder.local().eventLoopGroup())
                    .localAddress(LocalAddress.ANY))
                .bind()
                .syncUninterruptibly();
            this.channels.add(channelFuture);
        }

        return channelFuture.channel().localAddress();
    }

    public void stop() {
        this.running = false;

        for (ChannelFuture channelFuture : this.channels) {
            try {
                channelFuture.channel().close().sync();
            } catch (InterruptedException var4) {
                LOGGER.error("Interrupted whilst closing channel");
            }
        }
    }

    public void tick() {
        synchronized (this.connections) {
            this.addPending();
            if (SpigotConfig.playerShuffle > 0 && MinecraftServer.currentTick % SpigotConfig.playerShuffle == 0) {
                Collections.shuffle(this.connections);
            }

            Iterator<Connection> iterator = this.connections.iterator();

            while (iterator.hasNext()) {
                Connection connection = iterator.next();
                if (!connection.isConnecting()) {
                    if (connection.isConnected()) {
                        try {
                            connection.tick();
                        } catch (Exception var7) {
                            if (connection.isMemoryConnection()) {
                                throw new ReportedException(CrashReport.forThrowable(var7, "Ticking memory connection"));
                            }

                            LOGGER.warn("Failed to handle packet for {}", connection.getLoggableAddress(this.server.logIPs()), var7);
                            Component component = Component.literal("Internal server error");
                            connection.send(new ClientboundDisconnectPacket(component), PacketSendListener.thenRun(() -> connection.disconnect(component)));
                            connection.setReadOnly();
                        }
                    } else if (!connection.preparing) {
                        iterator.remove();
                        connection.handleDisconnection();
                    }
                }
            }
        }
    }

    public MinecraftServer getServer() {
        return this.server;
    }

    public List<Connection> getConnections() {
        return this.connections;
    }

    static class LatencySimulator extends ChannelInboundHandlerAdapter {
        private static final Timer TIMER = new HashedWheelTimer();
        private final int delay;
        private final int jitter;
        private final List<ServerConnectionListener.LatencySimulator.DelayedMessage> queuedMessages = Lists.newArrayList();

        public LatencySimulator(int delay, int jitter) {
            this.delay = delay;
            this.jitter = jitter;
        }

        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            this.delayDownstream(ctx, msg);
        }

        private void delayDownstream(ChannelHandlerContext ctx, Object msg) {
            int i = this.delay + (int)(Math.random() * this.jitter);
            this.queuedMessages.add(new ServerConnectionListener.LatencySimulator.DelayedMessage(ctx, msg));
            TIMER.newTimeout(this::onTimeout, i, TimeUnit.MILLISECONDS);
        }

        private void onTimeout(Timeout timeout) {
            ServerConnectionListener.LatencySimulator.DelayedMessage delayedMessage = this.queuedMessages.remove(0);
            delayedMessage.ctx.fireChannelRead(delayedMessage.msg);
        }

        static class DelayedMessage {
            public final ChannelHandlerContext ctx;
            public final Object msg;

            public DelayedMessage(ChannelHandlerContext ctx, Object msg) {
                this.ctx = ctx;
                this.msg = msg;
            }
        }
    }
}
