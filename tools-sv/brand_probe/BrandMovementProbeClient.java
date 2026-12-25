import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketType;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.common.CommonPacketTypes;
import net.minecraft.network.protocol.common.ServerboundClientInformationPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundPongPacket;
import net.minecraft.network.protocol.common.custom.BrandPayload;
import net.minecraft.network.protocol.configuration.ClientboundCodeOfConductPacket;
import net.minecraft.network.protocol.configuration.ClientboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ClientboundSelectKnownPacks;
import net.minecraft.network.protocol.configuration.ConfigurationPacketTypes;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.configuration.ServerboundAcceptCodeOfConductPacket;
import net.minecraft.network.protocol.configuration.ServerboundFinishConfigurationPacket;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.GamePacketTypes;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.network.protocol.handshake.ClientIntent;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.network.protocol.handshake.HandshakeProtocols;
import net.minecraft.network.protocol.login.ClientboundLoginCompressionPacket;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;
import net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket;
import net.minecraft.network.protocol.login.LoginPacketTypes;
import net.minecraft.network.protocol.login.LoginProtocols;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.network.protocol.login.ServerboundLoginAcknowledgedPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.phys.Vec3;

/**
 * Real TCP socket Minecraft 1.21.11 (protocol 774) offline-mode client probe.
 *
 * Uses UlyxSpigot's own 1.21.11 StreamCodecs and ProtocolInfo.Details packet-ID tables
 * to perform a full Handshake -> Login -> Configuration -> Play session over localhost TCP,
 * capturing F3 minecraft:brand, executing /version from the client in-game, and testing
 * 60-block single-packet horizontal jumps plus lateral movement across a ground obstacle.
 */
public final class BrandMovementProbeClient implements AutoCloseable {
    private static final PrintStream RAW_OUT = System.out;
    private record TeleportRecord(int id, double x, double y, double z, float yRot, float xRot, long timestampMs) {}

    private final String host;
    private final int port;
    private final String botName;
    private final Path outDir;
    private final boolean interactive;
    private final boolean collectBrandAndVersion;

    private final RegistryAccess builtinRegistries;
    private final Map<PacketType<?>, Integer> handshakeSbIds;
    private final Map<PacketType<?>, Integer> loginCbIds;
    private final Map<PacketType<?>, Integer> loginSbIds;
    private final Map<PacketType<?>, Integer> configCbIds;
    private final Map<PacketType<?>, Integer> configSbIds;
    private final Map<PacketType<?>, Integer> gameCbIds;
    private final Map<PacketType<?>, Integer> gameSbIds;

    private Socket socket;
    private InputStream in;
    private OutputStream out;

    private final Object writeLock = new Object();
    private final Object stateLock = new Object();
    private final Deflater deflater = new Deflater();
    private final Inflater inflater = new Inflater();
    private volatile int compressionThreshold = -1;

    private volatile String configBrand;
    private volatile String playBrand;
    private volatile PositionMoveRotation currentPosRot = new PositionMoveRotation(Vec3.ZERO, Vec3.ZERO, 0.0F, 0.0F);
    private volatile boolean initialSpawnReceived = false;
    private volatile boolean playerLoadedSent = false;
    private volatile String disconnectReason;
    private final AtomicBoolean closing = new AtomicBoolean(false);

    private final List<TeleportRecord> teleports = new CopyOnWriteArrayList<>();
    private final List<String> systemChatMessages = new ArrayList<>();

    public BrandMovementProbeClient(
        String host,
        int port,
        String botName,
        Path outDir,
        boolean interactive,
        boolean collectBrandAndVersion
    ) {
        this.host = host;
        this.port = port;
        this.botName = botName;
        this.outDir = outDir;
        this.interactive = interactive;
        this.collectBrandAndVersion = collectBrandAndVersion;

        this.builtinRegistries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        this.handshakeSbIds = mapPacketIds(HandshakeProtocols.SERVERBOUND_TEMPLATE.details());
        this.loginCbIds = mapPacketIds(LoginProtocols.CLIENTBOUND_TEMPLATE.details());
        this.loginSbIds = mapPacketIds(LoginProtocols.SERVERBOUND_TEMPLATE.details());
        this.configCbIds = mapPacketIds(ConfigurationProtocols.CLIENTBOUND_TEMPLATE.details());
        this.configSbIds = mapPacketIds(ConfigurationProtocols.SERVERBOUND_TEMPLATE.details());
        this.gameCbIds = mapPacketIds(GameProtocols.CLIENTBOUND_TEMPLATE.details());
        this.gameSbIds = mapPacketIds(GameProtocols.SERVERBOUND_TEMPLATE.details());
    }

    private static Map<PacketType<?>, Integer> mapPacketIds(ProtocolInfo.Details details) {
        Map<PacketType<?>, Integer> map = new HashMap<>();
        details.listPackets(map::put);
        return Collections.unmodifiableMap(map);
    }

    private static int requireId(Map<PacketType<?>, Integer> table, PacketType<?> type) {
        Integer id = table.get(type);
        if (id == null) {
            throw new IllegalStateException("PacketType missing from protocol table: " + type);
        }
        return id;
    }

    private static void logDiag(String msg) {
        System.err.println("[BrandMovementProbeClient] " + msg);
        System.err.flush();
    }

    private static void emitEvent(String line) {
        RAW_OUT.println(line);
        RAW_OUT.flush();
    }

    private static int readRawVarInt(InputStream stream) throws IOException {
        int numRead = 0;
        int result = 0;
        while (true) {
            int b = stream.read();
            if (b < 0) {
                throw new EOFException("EOF while reading VarInt after " + numRead + " byte(s)");
            }
            result |= (b & 0x7F) << (7 * numRead);
            numRead++;
            if (numRead > 5) {
                throw new IOException("VarInt exceeds 5 bytes");
            }
            if ((b & 0x80) == 0) {
                return result;
            }
        }
    }

    private static void writeRawVarInt(OutputStream stream, int value) throws IOException {
        int v = value;
        while ((v & ~0x7F) != 0) {
            stream.write((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        stream.write(v);
    }

    private static byte[] encodeVarIntBytes(int value) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(5);
        try {
            writeRawVarInt(baos, value);
        } catch (IOException impossible) {
            throw new AssertionError(impossible);
        }
        return baos.toByteArray();
    }

    private static byte[] readExact(InputStream stream, int len) throws IOException {
        byte[] buf = new byte[len];
        int off = 0;
        while (off < len) {
            int n = stream.read(buf, off, len - off);
            if (n < 0) {
                throw new EOFException("EOF after " + off + "/" + len + " bytes");
            }
            off += n;
        }
        return buf;
    }

    private byte[] readPacketFrame() throws IOException {
        int outerLen = readRawVarInt(this.in);
        if (outerLen <= 0 || outerLen > 16 * 1024 * 1024) {
            throw new IOException("Invalid outer packet length: " + outerLen);
        }
        byte[] frame = readExact(this.in, outerLen);
        int threshold = this.compressionThreshold;
        if (threshold < 0) {
            return frame;
        }

        int numRead = 0;
        int uncompressedLen = 0;
        int offset = 0;
        while (true) {
            if (offset >= frame.length) {
                throw new EOFException("Truncated compression dataLength VarInt");
            }
            int b = frame[offset++] & 0xFF;
            uncompressedLen |= (b & 0x7F) << (7 * numRead);
            numRead++;
            if (numRead > 5) {
                throw new IOException("Compression dataLength VarInt exceeds 5 bytes");
            }
            if ((b & 0x80) == 0) {
                break;
            }
        }

        int rem = frame.length - offset;
        if (uncompressedLen == 0) {
            byte[] raw = new byte[rem];
            System.arraycopy(frame, offset, raw, 0, rem);
            return raw;
        }

        byte[] inflated = new byte[uncompressedLen];
        this.inflater.reset();
        this.inflater.setInput(frame, offset, rem);
        int pos = 0;
        try {
            while (pos < uncompressedLen) {
                int count = this.inflater.inflate(inflated, pos, uncompressedLen - pos);
                if (count == 0) {
                    if (this.inflater.finished() || this.inflater.needsDictionary()) {
                        break;
                    }
                    if (this.inflater.needsInput()) {
                        throw new EOFException("Incomplete zlib stream: got " + pos + "/" + uncompressedLen);
                    }
                }
                pos += count;
            }
        } catch (DataFormatException ex) {
            throw new IOException("Corrupt zlib packet payload", ex);
        }
        if (pos != uncompressedLen) {
            throw new IOException("Zlib length mismatch: expected " + uncompressedLen + ", got " + pos);
        }
        return inflated;
    }

    private <P> void sendPacket(
        int packetId,
        StreamCodec<? super RegistryFriendlyByteBuf, P> codec,
        P packet
    ) throws IOException {
        synchronized (this.writeLock) {
            ByteBuf rawBuf = Unpooled.buffer();
            byte[] rawBytes;
            try {
                RegistryFriendlyByteBuf rbuf = new RegistryFriendlyByteBuf(rawBuf, this.builtinRegistries);
                VarInt.write(rbuf, packetId);
                codec.encode(rbuf, packet);
                rawBytes = new byte[rbuf.readableBytes()];
                rbuf.readBytes(rawBytes);
            } finally {
                rawBuf.release();
            }

            int threshold = this.compressionThreshold;
            if (threshold < 0) {
                writeRawVarInt(this.out, rawBytes.length);
                this.out.write(rawBytes);
            } else if (rawBytes.length < threshold) {
                writeRawVarInt(this.out, 1 + rawBytes.length);
                this.out.write(0);
                this.out.write(rawBytes);
            } else {
                this.deflater.reset();
                this.deflater.setInput(rawBytes);
                this.deflater.finish();
                ByteArrayOutputStream compOut = new ByteArrayOutputStream(rawBytes.length);
                byte[] chunk = new byte[4096];
                while (!this.deflater.finished()) {
                    int n = this.deflater.deflate(chunk);
                    if (n > 0) {
                        compOut.write(chunk, 0, n);
                    }
                }
                byte[] compBytes = compOut.toByteArray();
                byte[] dataLenPrefix = encodeVarIntBytes(rawBytes.length);
                writeRawVarInt(this.out, dataLenPrefix.length + compBytes.length);
                this.out.write(dataLenPrefix);
                this.out.write(compBytes);
            }
            this.out.flush();
        }
    }

    private <P> P decodeBody(ByteBuf bodySlice, StreamCodec<? super RegistryFriendlyByteBuf, P> codec) {
        RegistryFriendlyByteBuf rbuf = new RegistryFriendlyByteBuf(bodySlice, this.builtinRegistries);
        return codec.decode(rbuf);
    }

    public void connectAndEnterPlay(int protocolVersion) throws IOException {
        this.socket = new Socket();
        this.socket.setTcpNoDelay(true);
        this.socket.setSoTimeout(30_000);
        this.socket.connect(new InetSocketAddress(this.host, this.port), 15_000);
        this.in = this.socket.getInputStream();
        this.out = new BufferedOutputStream(this.socket.getOutputStream());

        logDiag("Connected TCP socket to " + this.host + ":" + this.port + " (protocol=" + protocolVersion + ", bot=" + this.botName + ")");

        // 1. Handshake -> LOGIN
        int intentionId = 0;
        if (!this.handshakeSbIds.isEmpty()) {
            intentionId = this.handshakeSbIds.values().iterator().next();
        }
        sendPacket(
            intentionId,
            ClientIntentionPacket.STREAM_CODEC,
            new ClientIntentionPacket(protocolVersion, this.host, this.port, ClientIntent.LOGIN)
        );

        // 2. Login Hello (offline UUID matching Vanilla createOfflineProfile)
        UUID offlineUuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + this.botName).getBytes(StandardCharsets.UTF_8));
        sendPacket(
            requireId(this.loginSbIds, LoginPacketTypes.SERVERBOUND_HELLO),
            ServerboundHelloPacket.STREAM_CODEC,
            new ServerboundHelloPacket(this.botName, offlineUuid)
        );

        int loginCompressionId = requireId(this.loginCbIds, LoginPacketTypes.CLIENTBOUND_LOGIN_COMPRESSION);
        int loginDisconnectId = requireId(this.loginCbIds, LoginPacketTypes.CLIENTBOUND_LOGIN_DISCONNECT);
        int loginFinishedId = requireId(this.loginCbIds, LoginPacketTypes.CLIENTBOUND_LOGIN_FINISHED);

        while (true) {
            byte[] raw = readPacketFrame();
            ByteBuf buf = Unpooled.wrappedBuffer(raw);
            int pktId = VarInt.read(buf);
            if (pktId == loginCompressionId) {
                ClientboundLoginCompressionPacket pkt = decodeBody(buf, ClientboundLoginCompressionPacket.STREAM_CODEC);
                this.compressionThreshold = pkt.getCompressionThreshold();
                logDiag("Enabled login compression threshold=" + this.compressionThreshold);
            } else if (pktId == loginDisconnectId) {
                ClientboundLoginDisconnectPacket pkt = decodeBody(buf, ClientboundLoginDisconnectPacket.STREAM_CODEC);
                throw new IOException("Disconnected during Login: " + pkt.reason().getString());
            } else if (pktId == loginFinishedId) {
                ClientboundLoginFinishedPacket pkt = decodeBody(buf, ClientboundLoginFinishedPacket.STREAM_CODEC);
                logDiag("Login finished for profile " + pkt.gameProfile().name() + " (" + pkt.gameProfile().id() + ")");
                sendPacket(
                    requireId(this.loginSbIds, LoginPacketTypes.SERVERBOUND_LOGIN_ACKNOWLEDGED),
                    ServerboundLoginAcknowledgedPacket.STREAM_CODEC,
                    ServerboundLoginAcknowledgedPacket.INSTANCE
                );
                break;
            } else {
                throw new IOException("Unexpected Login packet ID: 0x" + Integer.toHexString(pktId));
            }
        }

        // 3. Configuration Phase
        sendPacket(
            requireId(this.configSbIds, CommonPacketTypes.SERVERBOUND_CLIENT_INFORMATION),
            ServerboundClientInformationPacket.STREAM_CODEC,
            new ServerboundClientInformationPacket(ClientInformation.createDefault())
        );

        int cfgCustomPayloadId = requireId(this.configCbIds, CommonPacketTypes.CLIENTBOUND_CUSTOM_PAYLOAD);
        int cfgDisconnectId = requireId(this.configCbIds, CommonPacketTypes.CLIENTBOUND_DISCONNECT);
        int cfgKeepAliveId = requireId(this.configCbIds, CommonPacketTypes.CLIENTBOUND_KEEP_ALIVE);
        int cfgPingId = requireId(this.configCbIds, CommonPacketTypes.CLIENTBOUND_PING);
        int cfgSelectKnownPacksId = requireId(this.configCbIds, ConfigurationPacketTypes.CLIENTBOUND_SELECT_KNOWN_PACKS);
        int cfgCodeOfConductId = requireId(this.configCbIds, ConfigurationPacketTypes.CLIENTBOUND_CODE_OF_CONDUCT);
        int cfgFinishId = requireId(this.configCbIds, ConfigurationPacketTypes.CLIENTBOUND_FINISH_CONFIGURATION);

        while (true) {
            byte[] raw = readPacketFrame();
            ByteBuf buf = Unpooled.wrappedBuffer(raw);
            int pktId = VarInt.read(buf);
            if (pktId == cfgCustomPayloadId) {
                ClientboundCustomPayloadPacket pkt = decodeBody(buf, ClientboundCustomPayloadPacket.CONFIG_STREAM_CODEC);
                if (pkt.payload() instanceof BrandPayload brandPayload) {
                    this.configBrand = brandPayload.brand();
                    logDiag("Captured Configuration minecraft:brand = " + this.configBrand);
                }
            } else if (pktId == cfgSelectKnownPacksId) {
                ClientboundSelectKnownPacks pkt = decodeBody(buf, ClientboundSelectKnownPacks.STREAM_CODEC);
                sendPacket(
                    requireId(this.configSbIds, ConfigurationPacketTypes.SERVERBOUND_SELECT_KNOWN_PACKS),
                    ServerboundSelectKnownPacks.STREAM_CODEC,
                    new ServerboundSelectKnownPacks(pkt.knownPacks())
                );
            } else if (pktId == cfgCodeOfConductId) {
                decodeBody(buf, ClientboundCodeOfConductPacket.STREAM_CODEC);
                sendPacket(
                    requireId(this.configSbIds, ConfigurationPacketTypes.SERVERBOUND_ACCEPT_CODE_OF_CONDUCT),
                    ServerboundAcceptCodeOfConductPacket.STREAM_CODEC,
                    ServerboundAcceptCodeOfConductPacket.INSTANCE
                );
            } else if (pktId == cfgKeepAliveId) {
                ClientboundKeepAlivePacket pkt = decodeBody(buf, ClientboundKeepAlivePacket.STREAM_CODEC);
                sendPacket(
                    requireId(this.configSbIds, CommonPacketTypes.SERVERBOUND_KEEP_ALIVE),
                    ServerboundKeepAlivePacket.STREAM_CODEC,
                    new ServerboundKeepAlivePacket(pkt.getId())
                );
            } else if (pktId == cfgPingId) {
                ClientboundPingPacket pkt = decodeBody(buf, ClientboundPingPacket.STREAM_CODEC);
                sendPacket(
                    requireId(this.configSbIds, CommonPacketTypes.SERVERBOUND_PONG),
                    ServerboundPongPacket.STREAM_CODEC,
                    new ServerboundPongPacket(pkt.getId())
                );
            } else if (pktId == cfgDisconnectId) {
                ClientboundDisconnectPacket pkt = decodeBody(buf, ClientboundDisconnectPacket.STREAM_CODEC);
                throw new IOException("Disconnected during Configuration: " + pkt.reason().getString());
            } else if (pktId == cfgFinishId) {
                decodeBody(buf, ClientboundFinishConfigurationPacket.STREAM_CODEC);
                sendPacket(
                    requireId(this.configSbIds, ConfigurationPacketTypes.SERVERBOUND_FINISH_CONFIGURATION),
                    ServerboundFinishConfigurationPacket.STREAM_CODEC,
                    ServerboundFinishConfigurationPacket.INSTANCE
                );
                logDiag("Configuration complete -> entering Play phase");
                break;
            }
        }

        // 4. Start Play reader thread
        Thread reader = new Thread(this::playReaderLoop, "probe-play-reader");
        reader.setDaemon(true);
        reader.start();

        // Wait for initial spawn ClientboundPlayerPositionPacket
        long deadline = System.currentTimeMillis() + 20_000L;
        synchronized (this.stateLock) {
            while (!this.initialSpawnReceived && this.disconnectReason == null) {
                long rem = deadline - System.currentTimeMillis();
                if (rem <= 0) {
                    break;
                }
                try {
                    this.stateLock.wait(Math.min(250L, rem));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted waiting for initial spawn position", ie);
                }
            }
        }
        if (this.disconnectReason != null) {
            throw new IOException("Disconnected waiting for spawn: " + this.disconnectReason);
        }
        if (!this.initialSpawnReceived) {
            throw new IOException("Timed out waiting for initial spawn ClientboundPlayerPositionPacket");
        }

        // Send initial settle packet at spawn
        PositionMoveRotation spawn = this.currentPosRot;
        sendMovePosRot(spawn.position().x, spawn.position().y, spawn.position().z, spawn.yRot(), spawn.xRot(), true);
    }

    private void playReaderLoop() {
        int customPayloadId = requireId(this.gameCbIds, CommonPacketTypes.CLIENTBOUND_CUSTOM_PAYLOAD);
        int disconnectId = requireId(this.gameCbIds, CommonPacketTypes.CLIENTBOUND_DISCONNECT);
        int keepAliveId = requireId(this.gameCbIds, CommonPacketTypes.CLIENTBOUND_KEEP_ALIVE);
        int pingId = requireId(this.gameCbIds, CommonPacketTypes.CLIENTBOUND_PING);
        int playerPosId = requireId(this.gameCbIds, GamePacketTypes.CLIENTBOUND_PLAYER_POSITION);
        int systemChatId = requireId(this.gameCbIds, GamePacketTypes.CLIENTBOUND_SYSTEM_CHAT);

        int sbKeepAliveId = requireId(this.gameSbIds, CommonPacketTypes.SERVERBOUND_KEEP_ALIVE);
        int sbPongId = requireId(this.gameSbIds, CommonPacketTypes.SERVERBOUND_PONG);
        int sbAcceptTpId = requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_ACCEPT_TELEPORTATION);
        int sbPlayerLoadedId = requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_PLAYER_LOADED);

        try {
            while (!this.closing.get()) {
                byte[] raw = readPacketFrame();
                ByteBuf buf = Unpooled.wrappedBuffer(raw);
                int pktId = VarInt.read(buf);
                if (pktId == keepAliveId) {
                    ClientboundKeepAlivePacket pkt = decodeBody(buf, ClientboundKeepAlivePacket.STREAM_CODEC);
                    sendPacket(sbKeepAliveId, ServerboundKeepAlivePacket.STREAM_CODEC, new ServerboundKeepAlivePacket(pkt.getId()));
                } else if (pktId == pingId) {
                    ClientboundPingPacket pkt = decodeBody(buf, ClientboundPingPacket.STREAM_CODEC);
                    sendPacket(sbPongId, ServerboundPongPacket.STREAM_CODEC, new ServerboundPongPacket(pkt.getId()));
                } else if (pktId == customPayloadId) {
                    ClientboundCustomPayloadPacket pkt = decodeBody(buf, ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC);
                    if (pkt.payload() instanceof BrandPayload brandPayload) {
                        this.playBrand = brandPayload.brand();
                        logDiag("Captured Play minecraft:brand = " + this.playBrand);
                    }
                } else if (pktId == playerPosId) {
                    ClientboundPlayerPositionPacket pkt = decodeBody(buf, ClientboundPlayerPositionPacket.STREAM_CODEC);
                    PositionMoveRotation next = PositionMoveRotation.calculateAbsolute(this.currentPosRot, pkt.change(), pkt.relatives());
                    this.currentPosRot = next;
                    TeleportRecord rec = new TeleportRecord(
                        pkt.id(),
                        next.position().x,
                        next.position().y,
                        next.position().z,
                        next.yRot(),
                        next.xRot(),
                        System.currentTimeMillis()
                    );
                    this.teleports.add(rec);
                    logDiag(String.format(
                        Locale.ROOT,
                        "Received ClientboundPlayerPositionPacket id=%d -> (%.3f, %.3f, %.3f)",
                        rec.id(), rec.x(), rec.y(), rec.z()
                    ));
                    sendPacket(sbAcceptTpId, ServerboundAcceptTeleportationPacket.STREAM_CODEC, new ServerboundAcceptTeleportationPacket(pkt.id()));
                    if (!this.playerLoadedSent) {
                        this.playerLoadedSent = true;
                        sendPacket(sbPlayerLoadedId, ServerboundPlayerLoadedPacket.STREAM_CODEC, new ServerboundPlayerLoadedPacket());
                    }
                    synchronized (this.stateLock) {
                        this.initialSpawnReceived = true;
                        this.stateLock.notifyAll();
                    }
                } else if (pktId == systemChatId) {
                    ClientboundSystemChatPacket pkt = decodeBody(buf, ClientboundSystemChatPacket.STREAM_CODEC);
                    if (!pkt.overlay()) {
                        String text = pkt.content().getString();
                        logDiag("Received SystemChat: " + text);
                        synchronized (this.stateLock) {
                            this.systemChatMessages.add(text);
                            this.stateLock.notifyAll();
                        }
                    }
                } else if (pktId == disconnectId) {
                    ClientboundDisconnectPacket pkt = decodeBody(buf, ClientboundDisconnectPacket.STREAM_CODEC);
                    String reason = pkt.reason().getString();
                    logDiag("Received Play Disconnect: " + reason);
                    synchronized (this.stateLock) {
                        this.disconnectReason = reason;
                        this.stateLock.notifyAll();
                    }
                    return;
                }
            }
        } catch (IOException ex) {
            if (!this.closing.get()) {
                logDiag("Play reader loop ended: " + ex);
                synchronized (this.stateLock) {
                    if (this.disconnectReason == null) {
                        this.disconnectReason = ex.toString();
                    }
                    this.stateLock.notifyAll();
                }
            }
        }
    }

    private void sendMovePosRot(double x, double y, double z, float yRot, float xRot, boolean onGround) throws IOException {
        sendPacket(
            requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_MOVE_PLAYER_POS_ROT),
            ServerboundMovePlayerPacket.PosRot.STREAM_CODEC,
            new ServerboundMovePlayerPacket.PosRot(x, y, z, yRot, xRot, onGround, false)
        );
        sendPacket(
            requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_CLIENT_TICK_END),
            ServerboundClientTickEndPacket.STREAM_CODEC,
            ServerboundClientTickEndPacket.INSTANCE
        );
        PositionMoveRotation cur = this.currentPosRot;
        this.currentPosRot = new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, yRot, xRot);
    }

    private void sendMovePos(double x, double y, double z, boolean onGround) throws IOException {
        sendPacket(
            requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_MOVE_PLAYER_POS),
            ServerboundMovePlayerPacket.Pos.STREAM_CODEC,
            new ServerboundMovePlayerPacket.Pos(x, y, z, onGround, false)
        );
        sendPacket(
            requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_CLIENT_TICK_END),
            ServerboundClientTickEndPacket.STREAM_CODEC,
            ServerboundClientTickEndPacket.INSTANCE
        );
        PositionMoveRotation cur = this.currentPosRot;
        this.currentPosRot = new PositionMoveRotation(new Vec3(x, y, z), Vec3.ZERO, cur.yRot(), cur.xRot());
    }

    private void writeBrandFile() throws IOException {
        String brand = this.playBrand != null ? this.playBrand : this.configBrand;
        if (brand == null || brand.isEmpty()) {
            throw new IllegalStateException("Server did not send minecraft:brand CustomPayload in Configuration or Play phase");
        }
        Files.createDirectories(this.outDir);
        Files.writeString(this.outDir.resolve("D-brand.txt"), brand + "\n", StandardCharsets.UTF_8);
        logDiag("Wrote D-brand.txt: " + brand);
    }

    private List<String> executeInGameVersionCommand() throws IOException {
        synchronized (this.stateLock) {
            if (!this.systemChatMessages.isEmpty()) {
                logDiag("Clearing " + this.systemChatMessages.size() + " pre-command system chat message(s)");
                this.systemChatMessages.clear();
            }
        }

        sendPacket(
            requireId(this.gameSbIds, GamePacketTypes.SERVERBOUND_CHAT_COMMAND),
            ServerboundChatCommandPacket.STREAM_CODEC,
            new ServerboundChatCommandPacket("version")
        );
        logDiag("Sent ServerboundChatCommandPacket(\"version\")");

        long start = System.currentTimeMillis();
        long deadline = start + 12_000L;
        long lastMsgAt = start;
        int seenCount = 0;

        synchronized (this.stateLock) {
            while (true) {
                if (this.disconnectReason != null) {
                    throw new IOException("Disconnected while awaiting /version output: " + this.disconnectReason);
                }
                long now = System.currentTimeMillis();
                if (this.systemChatMessages.size() > seenCount) {
                    seenCount = this.systemChatMessages.size();
                    lastMsgAt = now;
                }
                boolean hasRunningLine = false;
                boolean hasUpdatesLine = false;
                for (String msg : this.systemChatMessages) {
                    if (msg.contains("This server is running")) {
                        hasRunningLine = true;
                    }
                    if (msg.contains("updates:") || msg.contains("github.com")) {
                        hasUpdatesLine = true;
                    }
                }
                if (hasRunningLine && hasUpdatesLine && (now - lastMsgAt) >= 600L) {
                    break;
                }
                if (seenCount > 0 && (now - lastMsgAt) >= 2_500L) {
                    break;
                }
                if (now >= deadline) {
                    break;
                }
                try {
                    this.stateLock.wait(200L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted awaiting /version response", ie);
                }
            }
            List<String> lines = new ArrayList<>();
            for (String msg : this.systemChatMessages) {
                for (String split : msg.split("\\r?\\n")) {
                    if (!split.isEmpty()) {
                        lines.add(split);
                    }
                }
            }
            if (lines.isEmpty()) {
                throw new IllegalStateException("In-game /version command produced 0 system chat messages");
            }
            Files.writeString(this.outDir.resolve("D-ingame-version.txt"), String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
            logDiag("Wrote D-ingame-version.txt (" + lines.size() + " line(s))");
            return lines;
        }
    }

    private void awaitConsoleTeleport(int minTeleportCountAfter, double expectedX, double expectedY, double expectedZ) throws IOException {
        long deadline = System.currentTimeMillis() + 8_000L;
        while (System.currentTimeMillis() < deadline) {
            if (this.disconnectReason != null) {
                throw new IOException("Disconnected while awaiting console tp: " + this.disconnectReason);
            }
            if (this.teleports.size() > minTeleportCountAfter) {
                TeleportRecord latest = this.teleports.get(this.teleports.size() - 1);
                double dx = Math.abs(latest.x() - expectedX);
                double dy = Math.abs(latest.y() - expectedY);
                double dz = Math.abs(latest.z() - expectedZ);
                if (dx < 0.01 && dy < 0.01 && dz < 0.01) {
                    return;
                }
            }
            sleepQuiet(40L);
        }
        throw new IOException(String.format(
            Locale.ROOT,
            "Timed out awaiting console teleport to (%.3f, %.3f, %.3f); teleports=%d",
            expectedX, expectedY, expectedZ, this.teleports.size()
        ));
    }

    private int performSinglePacketMoveStep(
        int minTeleportCountAfter,
        double startX,
        double startY,
        double startZ,
        double targetX,
        double targetY,
        double targetZ
    ) throws IOException {
        awaitConsoleTeleport(minTeleportCountAfter, startX, startY, startZ);

        // Two settle ticks at start position so ServerGamePacketListenerImpl resets firstGood/lastGood and i == 1
        sendMovePosRot(startX, startY, startZ, 0.0F, 0.0F, true);
        sleepQuiet(80L);
        sendMovePosRot(startX, startY, startZ, 0.0F, 0.0F, true);
        sleepQuiet(130L);

        int teleportsBeforeMove = this.teleports.size();
        logDiag(String.format(
            Locale.ROOT,
            "Sending single ServerboundMovePlayerPacket.Pos from (%.3f, %.3f, %.3f) -> (%.3f, %.3f, %.3f)",
            startX, startY, startZ, targetX, targetY, targetZ
        ));
        sendMovePos(targetX, targetY, targetZ, true);

        // Give server ~10 ticks to process movement and (if rejected) send setback ClientboundPlayerPositionPacket
        sleepQuiet(500L);
        if (this.disconnectReason != null) {
            throw new IOException("Disconnected during movement step: " + this.disconnectReason);
        }
        return this.teleports.size() - teleportsBeforeMove;
    }

    private static void sleepQuiet(long ms) throws IOException {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted during sleep", ie);
        }
    }

    private static Map<String, String> parseKvTokens(String[] tokens, int startIdx) {
        Map<String, String> kv = new HashMap<>();
        for (int i = startIdx; i < tokens.length; i++) {
            int eq = tokens[i].indexOf('=');
            if (eq > 0) {
                kv.put(tokens[i].substring(0, eq), tokens[i].substring(eq + 1));
            }
        }
        return kv;
    }

    public void runSession() throws IOException {
        int protocolVersion = SharedConstants.getProtocolVersion();
        connectAndEnterPlay(protocolVersion);

        if (this.collectBrandAndVersion) {
            writeBrandFile();
        }

        if (!this.interactive) {
            if (this.collectBrandAndVersion) {
                sleepQuiet(250L);
                executeInGameVersionCommand();
            }
            return;
        }

        Vec3 spawn = this.currentPosRot.position();
        emitEvent(String.format(
            Locale.ROOT,
            "PROBE_READY spawnX=%.4f spawnY=%.4f spawnZ=%.4f tpCount=%d brand=%s",
            spawn.x, spawn.y, spawn.z, this.teleports.size(),
            this.playBrand != null ? this.playBrand : this.configBrand
        ));

        BufferedReader stdin = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = stdin.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = line.split("\\s+");
            String cmd = parts[0];
            if ("RUN_INGAME_VERSION".equals(cmd)) {
                List<String> verLines = executeInGameVersionCommand();
                emitEvent("PROBE_VERSION_DONE lines=" + verLines.size() + " tpCount=" + this.teleports.size());
            } else if ("QUERY_TP_COUNT".equals(cmd)) {
                emitEvent("PROBE_TP_COUNT tpCount=" + this.teleports.size());
            } else if ("STEP_MOVE".equals(cmd)) {
                Map<String, String> kv = parseKvTokens(parts, 1);
                String label = kv.getOrDefault("label", "move");
                int afterTpCount = Integer.parseInt(kv.get("afterTpCount"));
                double startX = Double.parseDouble(kv.get("startX"));
                double startY = Double.parseDouble(kv.get("startY"));
                double startZ = Double.parseDouble(kv.get("startZ"));
                double targetX = Double.parseDouble(kv.get("targetX"));
                double targetY = Double.parseDouble(kv.get("targetY"));
                double targetZ = Double.parseDouble(kv.get("targetZ"));
                int setbacks = performSinglePacketMoveStep(
                    afterTpCount, startX, startY, startZ, targetX, targetY, targetZ
                );
                Vec3 cur = this.currentPosRot.position();
                emitEvent(String.format(
                    Locale.ROOT,
                    "PROBE_MOVE_DONE label=%s setbacks=%d clientX=%.4f clientY=%.4f clientZ=%.4f tpCount=%d",
                    label, setbacks, cur.x, cur.y, cur.z, this.teleports.size()
                ));
            } else if ("QUIT".equals(cmd)) {
                emitEvent("PROBE_BYE");
                break;
            } else {
                throw new IllegalArgumentException("Unknown interactive command: " + line);
            }
        }
    }

    @Override
    public void close() {
        this.closing.set(true);
        this.deflater.end();
        this.inflater.end();
        if (this.socket != null) {
            try {
                this.socket.close();
            } catch (IOException ignored) {
            }
        }
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        String host = "127.0.0.1";
        int port = -1;
        String botName = "UlyxProbe";
        Path outDir = null;
        boolean interactive = false;
        boolean collectBrandAndVersion = true;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--host" -> host = args[++i];
                case "--port" -> port = Integer.parseInt(args[++i]);
                case "--bot" -> botName = args[++i];
                case "--out" -> outDir = Path.of(args[++i]);
                case "--interactive" -> interactive = true;
                case "--movement-only" -> collectBrandAndVersion = false;
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }
        if (port <= 0 || outDir == null) {
            throw new IllegalArgumentException("Required: --port <port> --out <dir>");
        }

        try (BrandMovementProbeClient client = new BrandMovementProbeClient(
            host, port, botName, outDir, interactive, collectBrandAndVersion
        )) {
            client.runSession();
        }
    }
}
